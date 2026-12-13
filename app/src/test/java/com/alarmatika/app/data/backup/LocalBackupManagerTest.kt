package com.alarmatika.app.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alarmatika.app.data.local.AlarmatikaDatabase
import com.alarmatika.app.data.repository.RoomActiveSessionRepository
import com.alarmatika.app.data.repository.RoomAlarmRepository
import com.alarmatika.app.domain.backup.BackupImportResult
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalBackupManagerTest {

    private lateinit var database: AlarmatikaDatabase
    private lateinit var repository: RoomAlarmRepository
    private lateinit var scheduler: RecordingScheduler
    private lateinit var backupManager: LocalBackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AlarmatikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomAlarmRepository(database.alarmDao())
        scheduler = RecordingScheduler()
        backupManager = LocalBackupManager(
            alarmRepository = repository,
            alarmScheduler = scheduler,
            activeSessionRepository = RoomActiveSessionRepository(database.activeAlarmSessionDao())
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun exportAndImportRoundTrip_restoresAllAlarmsAndSchedulesEnabledOnes() = runTest {
        val initialId1 = repository.upsert(
            Alarm(
                hour = 5,
                minute = 15,
                label = "Subuh",
                repeatDaysMask = 0b1111111,
                isEnabled = true,
                difficulty = DifficultyLevel.SULIT,
                questionCount = 4,
                maxSnoozeCount = 1,
                snoozeDurationMinutes = 10,
                ringtoneUri = "content://media/internal/audio/media/9",
                vibrateEnabled = true,
                volumeFloorPercent = 75
            )
        )
        val initialId2 = repository.upsert(
            Alarm(
                hour = 7,
                minute = 30,
                label = "Akhir Pekan",
                repeatDaysMask = 0b1100000,
                isEnabled = false,
                difficulty = DifficultyLevel.MUDAH,
                questionCount = 2,
                maxSnoozeCount = 0,
                snoozeDurationMinutes = 5,
                ringtoneUri = null,
                vibrateEnabled = false,
                volumeFloorPercent = 50
            )
        )

        val outStream = ByteArrayOutputStream()
        val exported = backupManager.exportToOutputStream(outStream, nowEpochMs = 1_700_000_000_000L)
        assertTrue(exported.isSuccess)
        assertEquals(2, exported.getOrThrow())
        val rawJson = outStream.toString(StandardCharsets.UTF_8.name())
        assertTrue(rawJson.contains("\"schemaVersion\": 1"))

        // Ganti kondisi DB dengan 1 alarm lama lain untuk membuktikan import mengganti & membatalkan jadwal lama
        repository.delete(initialId1)
        repository.delete(initialId2)
        val staleId = repository.upsert(
            Alarm(hour = 9, minute = 0, label = "Stale", isEnabled = true)
        )

        val importResult = backupManager.importFromInputStream(
            ByteArrayInputStream(rawJson.toByteArray(StandardCharsets.UTF_8))
        )
        assertTrue(importResult is BackupImportResult.Success)
        val success = importResult as BackupImportResult.Success
        assertEquals(2, success.restoredCount)
        assertEquals(1, success.scheduledCount)

        // Jadwal lama dibatalkan, hanya alarm aktif hasil restore yang dijadwalkan
        assertTrue(scheduler.cancelledIds.contains(staleId))
        assertEquals(1, scheduler.scheduledIds.size)

        val restored = repository.getAllAlarms()
        assertEquals(2, restored.size)
        assertEquals("Subuh", restored[0].label)
        assertEquals(DifficultyLevel.SULIT, restored[0].difficulty)
        assertEquals(4, restored[0].questionCount)
        assertEquals(75, restored[0].volumeFloorPercent)
        assertEquals("Akhir Pekan", restored[1].label)
        assertEquals(false, restored[1].isEnabled)
    }

    @Test
    fun corruptOversizedOrInvalidPayload_rejectedAtomicallyWithoutDamagingExistingAlarms() = runTest {
        val originalId = repository.upsert(
            Alarm(hour = 6, minute = 0, label = "Alarm Asli", isEnabled = true)
        )

        // 1. JSON korup
        val corrupt = backupManager.importFromJson("{not-valid-json")
        assertTrue(corrupt is BackupImportResult.Failure)

        // 2. schemaVersion tidak didukung
        val badVersion = backupManager.importFromJson(
            """{"schemaVersion":99,"exportedAtEpochMs":1000,"appVersion":"2.0","alarms":[]}"""
        )
        assertTrue(badVersion is BackupImportResult.Failure)

        // 3. Field di luar rentang (hour = 25)
        val outOfRange = backupManager.importFromJson(
            """
            {
              "schemaVersion": 1,
              "exportedAtEpochMs": 1000,
              "appVersion": "1.1.0-personal",
              "alarms": [
                {
                  "hour": 25,
                  "minute": 0,
                  "label": "Rusak",
                  "repeatDaysMask": 0,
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
        )
        assertTrue(outOfRange is BackupImportResult.Failure)

        // 4. Ukuran melebihi 1 MB via InputStream guard
        val oversizedBytes = ByteArray(LocalBackupManager.MAX_BACKUP_BYTES + 64) { 'a'.code.toByte() }
        val oversized = backupManager.importFromInputStream(ByteArrayInputStream(oversizedBytes))
        assertTrue(oversized is BackupImportResult.Failure)

        // Pastikan alarm lama tetap utuh 100% dan AlarmManager tidak tersentuh
        val remaining = repository.getAllAlarms()
        assertEquals(1, remaining.size)
        assertEquals(originalId, remaining.first().id)
        assertEquals("Alarm Asli", remaining.first().label)
        assertTrue(scheduler.scheduledIds.isEmpty())
        assertTrue(scheduler.cancelledIds.isEmpty())
    }

    private class RecordingScheduler : AlarmScheduler {
        val scheduledIds = mutableListOf<Long>()
        val cancelledIds = mutableListOf<Long>()

        override fun schedule(alarm: Alarm): Long? {
            scheduledIds.add(alarm.id)
            return alarm.updatedAtEpochMs + 60_000L
        }

        override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) = Unit
        override fun scheduleRetrigger(alarmId: Long, delayMs: Long) = Unit

        override fun cancel(alarmId: Long) {
            cancelledIds.add(alarmId)
        }
    }
}
