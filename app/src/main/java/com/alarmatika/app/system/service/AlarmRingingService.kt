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
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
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
import javax.inject.Inject

/**
 * Foreground Service (mediaPlayback) yang mengelola audio STREAM_ALARM, getar, WakeLock,
 * dan peluncuran [AlarmChallengeActivity] di atas lockscreen.
 */
@AndroidEntryPoint
class AlarmRingingService : Service() {

    @Inject lateinit var alarmRepository: AlarmRepository
    @Inject lateinit var alarmScheduler: AlarmScheduler
    @Inject lateinit var notificationHelper: AlarmNotificationHelper
    @Inject lateinit var stateHolder: AlarmRingingStateHolder

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var fallbackToneJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: AlarmIntents.ACTION_SERVICE_START
        when (action) {
            AlarmIntents.ACTION_SERVICE_START -> {
                val alarmId = intent?.getLongExtra(AlarmIntents.EXTRA_ALARM_ID, -1L) ?: -1L
                val snoozeCountUsed = intent?.getIntExtra(AlarmIntents.EXTRA_SNOOZE_COUNT_USED, 0) ?: 0
                if (alarmId <= 0L) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundWithPlaceholder(alarmId)
                serviceScope.launch {
                    handleStartAlarm(alarmId = alarmId, snoozeCountUsed = snoozeCountUsed)
                }
            }
            AlarmIntents.ACTION_SERVICE_UPDATE_PROGRESS -> {
                val solved = intent?.getIntExtra(AlarmIntents.EXTRA_SOLVED_COUNT, 0) ?: 0
                val wrong = intent?.getIntExtra(AlarmIntents.EXTRA_WRONG_ATTEMPTS, 0) ?: 0
                stateHolder.updateProgress(solved, wrong)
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

    private fun startForegroundWithPlaceholder(alarmId: Long) {
        val notification = notificationHelper.buildRingingNotification(
            alarmId = alarmId,
            alarmLabel = "",
            timeText = "Alarmatika"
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

    private suspend fun handleStartAlarm(alarmId: Long, snoozeCountUsed: Int) {
        val alarm = alarmRepository.getById(alarmId)
        if (alarm == null) {
            stopEverythingAndFinish()
            return
        }

        val timeText = String.format("%02d:%02d", alarm.hour, alarm.minute)
        val notification = notificationHelper.buildRingingNotification(
            alarmId = alarm.id,
            alarmLabel = alarm.label,
            timeText = timeText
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

        stateHolder.setActive(
            ActiveRingingAlarm(
                alarm = alarm,
                startedAtEpochMs = System.currentTimeMillis(),
                solvedCount = 0,
                wrongAttempts = 0,
                snoozeCountUsed = snoozeCountUsed
            )
        )

        acquireHardTimeoutWakeLock()
        startAlarmAudio(alarm)
        if (alarm.vibrateEnabled) {
            startVibration()
        }
        launchChallengeActivity(alarm.id)
    }

    private suspend fun handleDismiss() {
        val active = stateHolder.activeAlarm.value
        if (active != null) {
            val alarm = active.alarm
            if (alarm.isRepeating) {
                alarmScheduler.schedule(alarm)
            } else {
                alarmRepository.setEnabled(alarm.id, false)
                alarmScheduler.cancel(alarm.id)
            }
        }
        stopEverythingAndFinish()
    }

    private suspend fun handleSnooze() {
        val active = stateHolder.activeAlarm.value
        if (active != null) {
            val alarm = active.alarm
            val nextSnoozeCount = active.snoozeCountUsed + 1
            if (nextSnoozeCount <= alarm.maxSnoozeCount) {
                val snoozeTriggerMs =
                    System.currentTimeMillis() + alarm.snoozeDurationMinutes * 60_000L
                alarmScheduler.scheduleSnooze(
                    alarmId = alarm.id,
                    triggerAtEpochMs = snoozeTriggerMs,
                    snoozeCountUsed = nextSnoozeCount
                )
            }
        }
        stopEverythingAndFinish()
    }

    private fun startAlarmAudio(alarm: Alarm) {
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
                player.prepare()
                player.start()
                mediaPlayer = player
                return
            } catch (_: Exception) {
                runCatching { player.release() }
            }
        }

        // Fallback internal berbasis ToneGenerator jika seluruh URI sistem/lokal gagal dibuka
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
        stopAlarmAudio()
        stopVibration()
        releaseWakeLock()
        stateHolder.clear()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopAlarmAudio()
        stopVibration()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        // Hard safety timeout 16 menit (> 15 menit auto-timeout) agar WakeLock tidak pernah bocor
        const val HARD_WAKELOCK_TIMEOUT_MS = 16L * 60_000L
    }
}
