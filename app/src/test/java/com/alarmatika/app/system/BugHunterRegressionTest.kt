package com.alarmatika.app.system

import android.app.Notification
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alarmatika.app.R
import com.alarmatika.app.data.backup.LocalBackupManager
import com.alarmatika.app.data.local.AlarmatikaDatabase
import com.alarmatika.app.data.repository.RoomActiveSessionRepository
import com.alarmatika.app.data.repository.RoomAlarmRepository
import com.alarmatika.app.domain.backup.BackupImportResult
import com.alarmatika.app.domain.math.MathQuestionGenerator
import com.alarmatika.app.domain.model.ActiveAlarmSession
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.SessionStatus
import com.alarmatika.app.domain.repository.ActiveSessionRepository
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import com.alarmatika.app.domain.scheduler.NextTriggerCalculator
import com.alarmatika.app.system.audio.AudioFadeController
import com.alarmatika.app.system.audio.AutoTimeoutWatcher
import com.alarmatika.app.system.notification.AlarmNotificationHelper
import com.alarmatika.app.system.scheduler.AlarmIntents
import com.alarmatika.app.system.scheduler.AlarmRescheduler
import com.alarmatika.app.system.service.AlarmCollisionQueue
import com.alarmatika.app.system.service.AlarmSessionPolicy
import com.alarmatika.app.ui.editor.AlarmEditorViewModel
import org.junit.Assert.assertNotNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BugHunterRegressionTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun collisionQueue_staleFinishedCall_doesNotPopActiveOrQueuedAlarm() {
        val queue = AlarmCollisionQueue()
        queue.onIncomingTrigger(alarmId = 1L)
        queue.onIncomingTrigger(alarmId = 2L)

        // Stale callback untuk alarmId=99 tidak boleh mengganggu alarm 1 yang aktif atau mengeluarkan alarm 2
        val staleResult = queue.onActiveFinished(finishedAlarmId = 99L)
        assertNull(staleResult)
        assertEquals(1L, queue.currentActiveId())
        assertEquals(1, queue.pendingCount())
    }

    @Test
    fun alarmRescheduler_disabledAlarmWithSnoozedSession_isClearedNotResurrected() = runTest {
        val now = 1_700_000_000_000L
        val disabledAlarm = Alarm(id = 7L, hour = 6, minute = 0, isEnabled = false)
        val sessions = mutableMapOf(
            7L to ActiveAlarmSession(
                alarmId = 7L,
                startedAtEpochMs = now - 60_000L,
                snoozeCountUsed = 1,
                status = SessionStatus.SNOOZED
            )
        )

        val alarmRepo = object : AlarmRepository {
            override fun observeAlarms(): Flow<List<Alarm>> = flowOf(listOf(disabledAlarm))
            override suspend fun getAllAlarms(): List<Alarm> = listOf(disabledAlarm)
            override suspend fun getById(id: Long): Alarm? = disabledAlarm.takeIf { it.id == id }
            override suspend fun getEnabledAlarms(): List<Alarm> = emptyList()
            override suspend fun upsert(alarm: Alarm): Long = alarm.id
            override suspend fun replaceAllAlarms(alarms: List<Alarm>): List<Alarm> = alarms
            override suspend fun setEnabled(id: Long, enabled: Boolean) = Unit
            override suspend fun delete(id: Long) = Unit
        }
        val sessionRepo = object : ActiveSessionRepository {
            override suspend fun getActiveRingingSession(): ActiveAlarmSession? = null
            override suspend fun getByAlarmId(alarmId: Long): ActiveAlarmSession? = sessions[alarmId]
            override suspend fun getAllSessions(): List<ActiveAlarmSession> = sessions.values.toList()
            override suspend fun saveSession(session: ActiveAlarmSession) { sessions[session.alarmId] = session }
            override suspend fun updateProgress(alarmId: Long, solvedCount: Int, wrongAttempts: Int) = Unit
            override suspend fun clearSession(alarmId: Long) { sessions.remove(alarmId) }
            override suspend fun clearAll() { sessions.clear() }
        }

        val snoozedScheduled = mutableListOf<Long>()
        val scheduler = object : AlarmScheduler {
            override fun schedule(alarm: Alarm): Long? = null
            override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) {
                snoozedScheduled.add(alarmId)
            }
            override fun scheduleRetrigger(alarmId: Long, delayMs: Long) = Unit
            override fun cancel(alarmId: Long) = Unit
        }

        val rescheduler = AlarmRescheduler(alarmRepo, sessionRepo, scheduler)
        val report = rescheduler.reconcileAll(nowEpochMs = now)

        assertTrue("Alarm nonaktif tidak boleh dijadwalkan ulang snooze-nya", snoozedScheduled.isEmpty())
        assertEquals(0, report.recoveredSessionCount)
        assertEquals(1, report.clearedStaleSessionCount)
        assertFalse("Sesi milik alarm nonaktif harus dibersihkan", sessions.containsKey(7L))
    }

    @Test
    fun alarmEditorViewModel_doubleTapSave_insertsOnlySingleAlarm() = runTest {
        var nextId = 1L
        val items = MutableStateFlow<List<Alarm>>(emptyList())
        val repo = object : AlarmRepository {
            override fun observeAlarms(): Flow<List<Alarm>> = items
            override suspend fun getAllAlarms(): List<Alarm> = items.value
            override suspend fun getById(id: Long): Alarm? = items.value.firstOrNull { it.id == id }
            override suspend fun getEnabledAlarms(): List<Alarm> = items.value.filter { it.isEnabled }
            override suspend fun upsert(alarm: Alarm): Long {
                val id = if (alarm.id == 0L) nextId++ else alarm.id
                val stored = alarm.copy(id = id)
                items.value = items.value.filterNot { it.id == id } + stored
                return id
            }
            override suspend fun replaceAllAlarms(alarms: List<Alarm>): List<Alarm> = alarms
            override suspend fun setEnabled(id: Long, enabled: Boolean) = Unit
            override suspend fun delete(id: Long) = Unit
        }
        val scheduler = object : AlarmScheduler {
            override fun schedule(alarm: Alarm): Long = 1_000L
            override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) = Unit
            override fun scheduleRetrigger(alarmId: Long, delayMs: Long) = Unit
            override fun cancel(alarmId: Long) = Unit
        }

        val vm = AlarmEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(AlarmEditorViewModel.ARG_ALARM_ID to -1L)),
            alarmRepository = repo,
            alarmScheduler = scheduler,
            nextTriggerCalculator = NextTriggerCalculator(),
            mathQuestionGenerator = MathQuestionGenerator()
        )
        advanceUntilIdle()

        var callbackCount = 0
        vm.saveAlarm(onSaved = { callbackCount++ })
        vm.saveAlarm(onSaved = { callbackCount++ })
        advanceUntilIdle()

        assertEquals(1, items.value.size)
        assertEquals(1, callbackCount)
    }

    @Test
    fun localBackupManager_whenSchedulerReturnsNull_reportsAccurateScheduledCount() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AlarmatikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomAlarmRepository(db.alarmDao())
            val sessionRepo = RoomActiveSessionRepository(db.activeAlarmSessionDao())
            sessionRepo.saveSession(
                ActiveAlarmSession(
                    alarmId = 99L,
                    startedAtEpochMs = 500L,
                    status = SessionStatus.SNOOZED
                )
            )
            val failingScheduler = object : AlarmScheduler {
                override fun schedule(alarm: Alarm): Long? = null
                override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) = Unit
                override fun scheduleRetrigger(alarmId: Long, delayMs: Long) = Unit
                override fun cancel(alarmId: Long) = Unit
            }
            val manager = LocalBackupManager(repo, failingScheduler, sessionRepo)
            val json = """
                {
                  "schemaVersion": 1,
                  "exportedAtEpochMs": 1000,
                  "appVersion": "1.1.0-personal",
                  "alarms": [
                    {
                      "hour": 6,
                      "minute": 30,
                      "label": "Kerja",
                      "repeatDaysMask": 31,
                      "isEnabled": true,
                      "difficulty": "SEDANG",
                      "questionCount": 3,
                      "maxSnoozeCount": 2,
                      "snoozeDurationMinutes": 5,
                      "ringtoneUri": null,
                      "vibrateEnabled": true,
                      "volumeFloorPercent": 60
                    }
                  ]
                }
            """.trimIndent()

            val result = manager.importFromJson(json)
            assertTrue(result is BackupImportResult.Success)
            val success = result as BackupImportResult.Success
            assertEquals(1, success.restoredCount)
            assertEquals(0, success.scheduledCount)
            assertTrue("Sesi lama harus dibersihkan setelah restore backup", sessionRepo.getAllSessions().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun notificationHelper_ringingTitleUsesCleanCopyWithoutBulletSeparator() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = AlarmNotificationHelper(context)
        val notification = helper.buildRingingNotification(
            alarmId = 1L,
            alarmLabel = "Subuh",
            timeText = "04:45",
            includeFullScreenIntent = true
        )
        val title = notification.extras.getString(Notification.EXTRA_TITLE) ?: ""
        assertFalse("Judul notifikasi tidak boleh memakai pemisah bullet", title.contains("•"))
        assertEquals(R.drawable.ic_notification_alarm, notification.smallIcon.resId)
        assertNotNull("Notifikasi aktif harus menyertakan fullScreenIntent", notification.fullScreenIntent)

        val placeholder = helper.buildRingingNotification(
            alarmId = 1L,
            alarmLabel = "",
            timeText = "Alarmatika",
            includeFullScreenIntent = false
        )
        assertNull(
            "Placeholder FGS tidak boleh memicu fullScreenIntent sebelum stateHolder terisi",
            placeholder.fullScreenIntent
        )
    }

    @Test
    fun sessionPolicy_snoozeAfter15Minutes_resetsTimeoutWindowAndPreservesSnoozeCount() {
        val originalStart = 1_700_000_000_000L
        val wakeFromSnoozeNow = originalStart + 16L * 60_000L
        val snoozedSession = ActiveAlarmSession(
            alarmId = 5L,
            startedAtEpochMs = originalStart,
            solvedCount = 1,
            wrongAttempts = 2,
            snoozeCountUsed = 1,
            originalAlarmVolume = 4,
            status = SessionStatus.SNOOZED
        )

        val resolved = AlarmSessionPolicy.resolveSessionStart(
            triggerType = AlarmIntents.TRIGGER_TYPE_SNOOZE,
            existingSession = snoozedSession,
            incomingSnoozeCount = 1,
            nowEpochMs = wakeFromSnoozeNow
        )

        assertEquals(wakeFromSnoozeNow, resolved.startedAtEpochMs)
        assertEquals(1, resolved.snoozeCountUsed)
        assertEquals(4, resolved.previouslySavedOriginalVolume)

        val remainingTimeoutMs = AutoTimeoutWatcher.computeRemainingMs(
            startedAtEpochMs = resolved.startedAtEpochMs,
            nowEpochMs = wakeFromSnoozeNow
        )
        assertEquals(
            "Alarm pasca snooze 15+ menit wajib mendapat jendela timeout penuh 15 menit",
            AutoTimeoutWatcher.DEFAULT_TIMEOUT_MS,
            remainingTimeoutMs
        )
    }

    @Test
    fun sessionPolicy_retriggerPreservesProgress_andFreshScheduleIgnoresStaleSession() {
        val originalStart = 1_700_000_000_000L
        val twoMinutesLater = originalStart + 2L * 60_000L
        val ringingSession = ActiveAlarmSession(
            alarmId = 8L,
            startedAtEpochMs = originalStart,
            solvedCount = 2,
            wrongAttempts = 1,
            snoozeCountUsed = 1,
            originalAlarmVolume = 5,
            status = SessionStatus.RINGING
        )

        // Force-close re-trigger mempertahankan timestamp & progres
        val retriggered = AlarmSessionPolicy.resolveSessionStart(
            triggerType = AlarmIntents.TRIGGER_TYPE_RETRIGGER,
            existingSession = ringingSession,
            incomingSnoozeCount = 0,
            nowEpochMs = twoMinutesLater
        )
        assertEquals(originalStart, retriggered.startedAtEpochMs)
        assertEquals(2, retriggered.solvedCount)
        assertEquals(1, retriggered.wrongAttempts)
        assertEquals(1, retriggered.snoozeCountUsed)

        // Jadwal baru hari berikutnya mengabaikan sesi basi agar tidak auto-timeout instan
        val nextDayNow = originalStart + 24L * 60L * 60_000L
        val freshScheduled = AlarmSessionPolicy.resolveSessionStart(
            triggerType = AlarmIntents.TRIGGER_TYPE_SCHEDULED,
            existingSession = ringingSession,
            incomingSnoozeCount = 0,
            nowEpochMs = nextDayNow
        )
        assertEquals(nextDayNow, freshScheduled.startedAtEpochMs)
        assertEquals(0, freshScheduled.solvedCount)
        assertEquals(0, freshScheduled.wrongAttempts)
        assertEquals(0, freshScheduled.snoozeCountUsed)
    }

    @Test
    fun sessionPolicy_rejectsSnoozeWhenQuotaExhausted_preventingAntiCheatBypass() {
        val noSnoozeAlarm = Alarm(id = 1L, hour = 5, minute = 0, maxSnoozeCount = 0)
        assertFalse(AlarmSessionPolicy.canAcceptSnooze(noSnoozeAlarm, snoozeCountUsed = 0))

        val twoSnoozeAlarm = Alarm(id = 2L, hour = 6, minute = 0, maxSnoozeCount = 2)
        assertTrue(AlarmSessionPolicy.canAcceptSnooze(twoSnoozeAlarm, snoozeCountUsed = 0))
        assertTrue(AlarmSessionPolicy.canAcceptSnooze(twoSnoozeAlarm, snoozeCountUsed = 1))
        assertFalse(AlarmSessionPolicy.canAcceptSnooze(twoSnoozeAlarm, snoozeCountUsed = 2))
    }

    @Test
    fun editorViewModel_fadeInToggleAndPresets_persistsAndRestoresPreviousDuration() = runTest {
        val saved = mutableListOf<Alarm>()
        val alarmRepo = object : AlarmRepository {
            override fun observeAlarms(): Flow<List<Alarm>> = MutableStateFlow(saved.toList())
            override suspend fun getAllAlarms(): List<Alarm> = saved.toList()
            override suspend fun getById(id: Long): Alarm? = saved.firstOrNull { it.id == id }
            override suspend fun getEnabledAlarms(): List<Alarm> = saved.filter { it.isEnabled }
            override suspend fun upsert(alarm: Alarm): Long {
                val persisted = alarm.copy(id = if (alarm.id > 0L) alarm.id else 10L)
                saved.removeAll { it.id == persisted.id }
                saved.add(persisted)
                return persisted.id
            }
            override suspend fun replaceAllAlarms(alarms: List<Alarm>): List<Alarm> = alarms
            override suspend fun setEnabled(id: Long, enabled: Boolean) = Unit
            override suspend fun delete(id: Long) = Unit
        }
        val scheduler = object : AlarmScheduler {
            override fun schedule(alarm: Alarm): Long? = 1_700_000_000_000L
            override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) = Unit
            override fun scheduleRetrigger(alarmId: Long, delayMs: Long) = Unit
            override fun cancel(alarmId: Long) = Unit
        }

        val vm = AlarmEditorViewModel(
            savedStateHandle = SavedStateHandle(),
            alarmRepository = alarmRepo,
            alarmScheduler = scheduler,
            nextTriggerCalculator = NextTriggerCalculator(),
            mathQuestionGenerator = MathQuestionGenerator()
        )
        advanceUntilIdle()

        // Default fade-in aktif 30 detik
        assertTrue(vm.uiState.value.isFadeInEnabled)
        assertEquals(30, vm.uiState.value.fadeInDurationSeconds)

        // Ubah ke preset 60 detik, lalu matikan -> 0 detik
        vm.updateFadeInDuration(60)
        assertEquals(60, vm.uiState.value.fadeInDurationSeconds)
        vm.updateFadeInEnabled(false)
        assertFalse(vm.uiState.value.isFadeInEnabled)
        assertEquals(0, vm.uiState.value.fadeInDurationSeconds)

        // Nyalakan kembali -> mengembalikan durasi terakhir (60 detik)
        vm.updateFadeInEnabled(true)
        assertTrue(vm.uiState.value.isFadeInEnabled)
        assertEquals(60, vm.uiState.value.fadeInDurationSeconds)

        // Matikan lalu simpan -> tersimpan fadeInDurationSeconds = 0
        vm.updateFadeInEnabled(false)
        vm.saveAlarm()
        advanceUntilIdle()
        assertEquals(1, saved.size)
        assertEquals(0, saved.first().fadeInDurationSeconds)
    }

    @Test
    fun backupManager_fadeInRoundTripAndLegacyV1JsonCompatibility() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AlarmatikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val alarmRepo = RoomAlarmRepository(db.alarmDao())
            val sessionRepo = RoomActiveSessionRepository(db.activeAlarmSessionDao())
            val scheduler = object : AlarmScheduler {
                override fun schedule(alarm: Alarm): Long? = 1_700_000_000_000L
                override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) = Unit
                override fun scheduleRetrigger(alarmId: Long, delayMs: Long) = Unit
                override fun cancel(alarmId: Long) = Unit
            }
            val manager = LocalBackupManager(alarmRepo, scheduler, sessionRepo)

            // 1. Round-trip fadeInDurationSeconds = 0 (mati) dan 10 detik
            alarmRepo.upsert(
                Alarm(
                    hour = 5,
                    minute = 15,
                    label = "Langsung Keras",
                    volumeFloorPercent = 100,
                    fadeInDurationSeconds = 0
                )
            )
            alarmRepo.upsert(
                Alarm(
                    hour = 6,
                    minute = 0,
                    label = "Fade Cepat",
                    volumeFloorPercent = 80,
                    fadeInDurationSeconds = 10
                )
            )
            val (exportedJson, count) = manager.exportToJson()
            assertEquals(2, count)

            val roundTrip = manager.importFromJson(exportedJson)
            assertTrue(roundTrip is BackupImportResult.Success)
            val restored = alarmRepo.getAllAlarms().associateBy { it.label }
            assertEquals(0, restored["Langsung Keras"]!!.fadeInDurationSeconds)
            assertEquals(10, restored["Fade Cepat"]!!.fadeInDurationSeconds)

            // 2. Backwards-compatibility: backup lama tanpa field fadeInDurationSeconds tetap diterima dengan default 30 detik
            val legacyJson = """
                {
                  "schemaVersion": 1,
                  "exportedAtEpochMs": 1700000000000,
                  "appVersion": "1.0.0",
                  "alarms": [
                    {
                      "hour": 5,
                      "minute": 30,
                      "label": "Backup Lama",
                      "repeatDaysMask": 31,
                      "isEnabled": true,
                      "difficulty": "SEDANG",
                      "questionCount": 3,
                      "maxSnoozeCount": 1,
                      "snoozeDurationMinutes": 5,
                      "ringtoneUri": null,
                      "vibrateEnabled": true,
                      "volumeFloorPercent": 70
                    }
                  ]
                }
            """.trimIndent()
            val legacyResult = manager.importFromJson(legacyJson)
            assertTrue(legacyResult is BackupImportResult.Success)
            val legacyAlarms = alarmRepo.getAllAlarms()
            assertEquals(1, legacyAlarms.size)
            assertEquals(30, legacyAlarms.first().fadeInDurationSeconds)

            // 3. Durasi fade-in di luar rentang (misal 90 detik) ditolak secara atomik
            val invalidJson = legacyJson.replace(
                "\"volumeFloorPercent\": 70",
                "\"volumeFloorPercent\": 70, \"fadeInDurationSeconds\": 90"
            )
            val invalidResult = manager.importFromJson(invalidJson)
            assertTrue(invalidResult is BackupImportResult.Failure)
            assertEquals(1, alarmRepo.getAllAlarms().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun audioFadeController_zeroDuration_returnsMaxGainImmediately() {
        assertEquals(AudioFadeController.MAX_GAIN, AudioFadeController.computeGain(0L, 0L), 0.0001f)
    }
}
