package com.alarmatika.app.system.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import com.alarmatika.app.domain.model.ActiveAlarmSession
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.SessionStatus
import com.alarmatika.app.domain.model.WakeUpOutcome
import com.alarmatika.app.domain.repository.ActiveSessionRepository
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import com.alarmatika.app.system.audio.AudioFadeController
import com.alarmatika.app.system.audio.AutoTimeoutWatcher
import com.alarmatika.app.system.audio.VolumeFloorEnforcer
import com.alarmatika.app.system.notification.AlarmNotificationHelper
import com.alarmatika.app.system.scheduler.AlarmIntents
import com.alarmatika.app.ui.challenge.AlarmChallengeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/**
 * Foreground Service (mediaPlayback) dengan:
 * - Persistensi sesi aktif Room + anti-force-close re-trigger (onTaskRemoved)
 * - Antrean benturan deterministik (tanpa 2 MediaPlayer tumpang tindih)
 * - Audio fade-in 30 detik + fallback otomatis
 * - Penguncian Volume Floor STREAM_ALARM + pemulihan volume asli
 * - Auto-timeout 15 menit (Missed Alarm + lepas WakeLock)
 */
@AndroidEntryPoint
class AlarmRingingService : Service() {

    @Inject lateinit var alarmRepository: AlarmRepository
    @Inject lateinit var activeSessionRepository: ActiveSessionRepository
    @Inject lateinit var alarmScheduler: AlarmScheduler
    @Inject lateinit var notificationHelper: AlarmNotificationHelper
    @Inject lateinit var stateHolder: AlarmRingingStateHolder
    @Inject lateinit var collisionQueue: AlarmCollisionQueue
    @Inject lateinit var audioFadeController: AudioFadeController
    @Inject lateinit var volumeFloorEnforcer: VolumeFloorEnforcer
    @Inject lateinit var autoTimeoutWatcher: AutoTimeoutWatcher
    @Inject lateinit var wakeUpHistoryLogger: WakeUpHistoryLogger

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var fallbackToneJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var transitioningAlarmId: Long? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: AlarmIntents.ACTION_SERVICE_START
        when (action) {
            AlarmIntents.ACTION_SERVICE_START -> {
                val alarmId = intent?.getLongExtra(AlarmIntents.EXTRA_ALARM_ID, -1L) ?: -1L
                val snoozeCountUsed = intent?.getIntExtra(AlarmIntents.EXTRA_SNOOZE_COUNT_USED, 0) ?: 0
                val triggerType = intent?.getStringExtra(AlarmIntents.EXTRA_TRIGGER_TYPE)
                    ?: AlarmIntents.TRIGGER_TYPE_SCHEDULED
                if (alarmId <= 0L) {
                    if (stateHolder.activeAlarm.value == null) {
                        // Penuhi kontrak startForegroundService Android 12-16 sebelum stopSelf
                        startForegroundWithPlaceholder(1L)
                        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                    return START_NOT_STICKY
                }
                if (stateHolder.activeAlarm.value == null) {
                    startForegroundWithPlaceholder(alarmId)
                }
                serviceScope.launch {
                    handleIncomingAlarm(
                        alarmId = alarmId,
                        incomingSnoozeCount = snoozeCountUsed,
                        triggerType = triggerType
                    )
                }
            }
            AlarmIntents.ACTION_SERVICE_UPDATE_PROGRESS -> {
                val solved = intent?.getIntExtra(AlarmIntents.EXTRA_SOLVED_COUNT, 0) ?: 0
                val wrong = intent?.getIntExtra(AlarmIntents.EXTRA_WRONG_ATTEMPTS, 0) ?: 0
                stateHolder.updateProgress(solved, wrong)
                val activeId = stateHolder.activeAlarm.value?.alarm?.id
                if (activeId != null) {
                    serviceScope.launch {
                        activeSessionRepository.updateProgress(activeId, solved, wrong)
                    }
                }
            }
            AlarmIntents.ACTION_SERVICE_DISMISS -> {
                serviceScope.launch {
                    handleDismiss()
                }
            }
            AlarmIntents.ACTION_SERVICE_SNOOZE -> {
                serviceScope.launch {
                    handleSnooze()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val active = stateHolder.activeAlarm.value
        if (active != null) {
            alarmScheduler.scheduleRetrigger(
                alarmId = active.alarm.id,
                delayMs = RETRIGGER_DELAY_MS
            )
        }
    }

    private fun startForegroundWithPlaceholder(alarmId: Long) {
        val notification = notificationHelper.buildRingingNotification(
            alarmId = alarmId,
            alarmLabel = "",
            timeText = "Alarmatika",
            includeFullScreenIntent = false
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                AlarmNotificationHelper.FOREGROUND_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(AlarmNotificationHelper.FOREGROUND_NOTIFICATION_ID, notification)
        }
    }

    private suspend fun handleIncomingAlarm(
        alarmId: Long,
        incomingSnoozeCount: Int,
        triggerType: String
    ) {
        when (collisionQueue.onIncomingTrigger(alarmId, incomingSnoozeCount, triggerType)) {
            is AlarmCollisionQueue.EnqueueDecision.QueuedBehind -> return
            AlarmCollisionQueue.EnqueueDecision.AlreadyActiveSameAlarm -> {
                launchChallengeActivity(alarmId)
                return
            }
            AlarmCollisionQueue.EnqueueDecision.StartImmediately -> {
                startAlarmSession(
                    alarmId = alarmId,
                    incomingSnoozeCount = incomingSnoozeCount,
                    triggerType = triggerType
                )
            }
        }
    }

    private suspend fun startAlarmSession(
        alarmId: Long,
        incomingSnoozeCount: Int,
        triggerType: String
    ) {
        val alarm = alarmRepository.getById(alarmId)
        if (alarm == null) {
            val next = collisionQueue.onActiveFinished(alarmId)
            if (next != null) {
                startAlarmSession(next.alarmId, next.snoozeCountUsed, next.triggerType)
            } else {
                stopEverythingAndFinish()
            }
            return
        }

        val now = System.currentTimeMillis()
        val existingSession = activeSessionRepository.getByAlarmId(alarm.id)
        val resolved = AlarmSessionPolicy.resolveSessionStart(
            triggerType = triggerType,
            existingSession = existingSession,
            incomingSnoozeCount = incomingSnoozeCount,
            nowEpochMs = now
        )

        val originalVolume = volumeFloorEnforcer.start(
            scope = serviceScope,
            floorPercent = alarm.volumeFloorPercent,
            previouslySavedOriginalVolume = resolved.previouslySavedOriginalVolume
        )

        val persistedSession = ActiveAlarmSession(
            alarmId = alarm.id,
            startedAtEpochMs = resolved.startedAtEpochMs,
            solvedCount = resolved.solvedCount,
            wrongAttempts = resolved.wrongAttempts,
            snoozeCountUsed = resolved.snoozeCountUsed,
            originalAlarmVolume = originalVolume,
            status = SessionStatus.RINGING
        )
        activeSessionRepository.saveSession(persistedSession)

        // Set state aktif SEBELUM memublikasikan notifikasi fullScreenIntent agar
        // AlarmChallengeActivity selalu langsung melihat sesi aktif saat dibuka sistem.
        stateHolder.setActive(
            ActiveRingingAlarm(
                alarm = alarm,
                startedAtEpochMs = resolved.startedAtEpochMs,
                solvedCount = resolved.solvedCount,
                wrongAttempts = resolved.wrongAttempts,
                snoozeCountUsed = resolved.snoozeCountUsed
            )
        )

        val timeText = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute)
        val notification = notificationHelper.buildRingingNotification(
            alarmId = alarm.id,
            alarmLabel = alarm.label,
            timeText = timeText,
            includeFullScreenIntent = true
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                AlarmNotificationHelper.FOREGROUND_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(AlarmNotificationHelper.FOREGROUND_NOTIFICATION_ID, notification)
        }

        acquireHardTimeoutWakeLock()
        startAlarmAudioWithFadeIn(alarm)
        if (alarm.vibrateEnabled) {
            startVibration()
        }

        autoTimeoutWatcher.start(
            scope = serviceScope,
            startedAtEpochMs = resolved.startedAtEpochMs,
            nowEpochMs = now,
            timeoutDurationMs = AutoTimeoutWatcher.DEFAULT_TIMEOUT_MS,
            onTimeout = { handleMissedTimeout() }
        )

        launchChallengeActivity(alarm.id)
    }

    private suspend fun handleDismiss() {
        val active = stateHolder.activeAlarm.value
        if (active == null) {
            stopEverythingAndFinish()
            return
        }
        val alarm = active.alarm
        if (transitioningAlarmId == alarm.id) return
        transitioningAlarmId = alarm.id
        try {
            autoTimeoutWatcher.cancel()
            wakeUpHistoryLogger.logSessionEnd(active = active, outcome = WakeUpOutcome.DISMISSED)
            activeSessionRepository.clearSession(alarm.id)
            rescheduleOrDisableAfterEnd(alarm)
            finishOrStartNextQueued(alarm.id)
        } finally {
            if (transitioningAlarmId == alarm.id) {
                transitioningAlarmId = null
            }
        }
    }

    private suspend fun handleMissedTimeout() {
        val active = stateHolder.activeAlarm.value
        if (active == null) {
            stopEverythingAndFinish()
            return
        }
        val alarm = active.alarm
        if (transitioningAlarmId == alarm.id) return
        transitioningAlarmId = alarm.id
        try {
            autoTimeoutWatcher.cancel()
            wakeUpHistoryLogger.logSessionEnd(active = active, outcome = WakeUpOutcome.MISSED)
            activeSessionRepository.clearSession(alarm.id)
            rescheduleOrDisableAfterEnd(alarm)
            notificationHelper.showMissedAlarmNotification(
                alarmId = alarm.id,
                alarmLabel = alarm.label,
                timeText = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute)
            )
            finishOrStartNextQueued(alarm.id)
        } finally {
            if (transitioningAlarmId == alarm.id) {
                transitioningAlarmId = null
            }
        }
    }

    private suspend fun handleSnooze() {
        val active = stateHolder.activeAlarm.value
        if (active == null) {
            stopEverythingAndFinish()
            return
        }
        val alarm = active.alarm
        // Anti-cheat: tolak snooze jika kuota sudah habis agar tidak bisa mematikan alarm tanpa soal
        if (!AlarmSessionPolicy.canAcceptSnooze(alarm, active.snoozeCountUsed)) {
            return
        }
        if (transitioningAlarmId == alarm.id) return
        transitioningAlarmId = alarm.id
        try {
            autoTimeoutWatcher.cancel()
            val nextSnoozeCount = active.snoozeCountUsed + 1
            val existing = activeSessionRepository.getByAlarmId(alarm.id)
            activeSessionRepository.saveSession(
                ActiveAlarmSession(
                    alarmId = alarm.id,
                    startedAtEpochMs = active.startedAtEpochMs,
                    solvedCount = active.solvedCount,
                    wrongAttempts = active.wrongAttempts,
                    snoozeCountUsed = nextSnoozeCount,
                    originalAlarmVolume = existing?.originalAlarmVolume,
                    status = SessionStatus.SNOOZED
                )
            )
            val snoozeTriggerMs =
                System.currentTimeMillis() + alarm.snoozeDurationMinutes * 60_000L
            alarmScheduler.scheduleSnooze(
                alarmId = alarm.id,
                triggerAtEpochMs = snoozeTriggerMs,
                snoozeCountUsed = nextSnoozeCount
            )
            finishOrStartNextQueued(alarm.id)
        } finally {
            if (transitioningAlarmId == alarm.id) {
                transitioningAlarmId = null
            }
        }
    }

    private suspend fun rescheduleOrDisableAfterEnd(alarm: Alarm) {
        if (alarm.isRepeating) {
            alarmScheduler.schedule(alarm)
        } else {
            alarmRepository.setEnabled(alarm.id, false)
            alarmScheduler.cancel(alarm.id)
        }
    }

    private suspend fun finishOrStartNextQueued(finishedAlarmId: Long) {
        autoTimeoutWatcher.cancel()
        stopAlarmAudio()
        stopVibration()
        val next = collisionQueue.onActiveFinished(finishedAlarmId)
        if (next != null) {
            startAlarmSession(next.alarmId, next.snoozeCountUsed, next.triggerType)
        } else {
            stopEverythingAndFinish()
        }
    }

    private fun startAlarmAudioWithFadeIn(alarm: Alarm) {
        stopAlarmAudio()

        val candidateUris = buildList {
            alarm.ringtoneUri?.takeIf { it.isNotBlank() }?.let { add(Uri.parse(it)) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.let { add(it) }
        }

        for (uri in candidateUris) {
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                player.setDataSource(this, uri)
                player.isLooping = true
                val fadeDurationMs = alarm.fadeInDurationSeconds
                    .coerceIn(0, Alarm.MAX_FADE_IN_SECONDS) * 1_000L
                val initialGain = if (fadeDurationMs > 0L) {
                    AudioFadeController.MIN_GAIN
                } else {
                    AudioFadeController.MAX_GAIN
                }
                player.setVolume(initialGain, initialGain)
                player.prepare()
                player.start()
                mediaPlayer = player

                if (fadeDurationMs > 0L) {
                    audioFadeController.startFadeIn(
                        scope = serviceScope,
                        durationMs = fadeDurationMs
                    ) { gain ->
                        runCatching { mediaPlayer?.setVolume(gain, gain) }
                    }
                }
                return
            } catch (_: Exception) {
                runCatching { player.release() }
            }
        }

        fallbackToneJob = serviceScope.launch(Dispatchers.Default) {
            val toneGenerator = runCatching {
                ToneGenerator(AudioManager.STREAM_ALARM, 90)
            }.getOrNull() ?: return@launch
            try {
                while (isActive) {
                    toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
                    delay(1_100L)
                }
            } finally {
                runCatching { toneGenerator.stopTone() }
                runCatching { toneGenerator.release() }
            }
        }
    }

    private fun stopAlarmAudio() {
        audioFadeController.stop()
        fallbackToneJob?.cancel()
        fallbackToneJob = null
        mediaPlayer?.let { player ->
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }

    private fun startVibration() {
        val vibrator = resolveVibrator() ?: return
        if (!vibrator.hasVibrator()) return
        val pattern = longArrayOf(0L, 600L, 400L, 600L, 800L)
        val effect = VibrationEffect.createWaveform(pattern, 0)
        runCatching { vibrator.vibrate(effect) }
    }

    private fun stopVibration() {
        resolveVibrator()?.let { runCatching { it.cancel() } }
    }

    private fun resolveVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun acquireHardTimeoutWakeLock() {
        releaseWakeLock()
        val powerManager = getSystemService(PowerManager::class.java) ?: return
        val lock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Alarmatika::AlarmRingingWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(HARD_WAKELOCK_TIMEOUT_MS)
        }
        wakeLock = lock
    }

    private fun releaseWakeLock() {
        wakeLock?.let { lock ->
            if (lock.isHeld) {
                runCatching { lock.release() }
            }
        }
        wakeLock = null
    }

    private fun launchChallengeActivity(alarmId: Long) {
        val intent = Intent(this, AlarmChallengeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
        }
        runCatching { startActivity(intent) }
    }

    private fun stopEverythingAndFinish() {
        autoTimeoutWatcher.cancel()
        stopAlarmAudio()
        stopVibration()
        volumeFloorEnforcer.stopAndRestore()
        releaseWakeLock()
        collisionQueue.clear()
        stateHolder.clear()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        autoTimeoutWatcher.cancel()
        stopAlarmAudio()
        stopVibration()
        volumeFloorEnforcer.stopAndRestore()
        releaseWakeLock()
        collisionQueue.clear()
        stateHolder.clear()
        transitioningAlarmId = null
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val HARD_WAKELOCK_TIMEOUT_MS = 16L * 60_000L
        const val RETRIGGER_DELAY_MS = 5_000L
    }
}
