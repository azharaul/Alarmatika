package com.alarmatika.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.alarmatika.app.data.local.AlarmatikaDatabase
import com.alarmatika.app.data.local.AlarmatikaMigrations
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.domain.model.WakeUpOutcome
import com.alarmatika.app.system.service.ActiveRingingAlarm
import com.alarmatika.app.system.service.WakeUpHistoryLogger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomMigrationV1ToV2AndHistoryTest {

    @get:Rule
    val migrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AlarmatikaDatabase::class.java
    )

    @Test
    fun migrate1To2_preservesAlarmsAndActiveSessionsAndCreatesWakeUpHistoryTable() = runTest {
        val dbName = "alarmatika-migration-test.db"

        // 1. Buat database v1 dan isi data pada tabel alarms + active_alarm_sessions
        migrationTestHelper.createDatabase(dbName, 1).apply {
            execSQL(
                """
                INSERT INTO alarms (
                    id, hour, minute, label, repeat_days_mask, is_enabled, difficulty,
                    question_count, max_snooze_count, snooze_duration_minutes, ringtone_uri,
                    vibrate_enabled, volume_floor_percent, created_at_epoch_ms, updated_at_epoch_ms
                ) VALUES (
                    42, 5, 30, 'Bangun Pagi', 31, 1, 'SEDANG',
                    3, 2, 5, NULL,
                    1, 60, 1700000000000, 1700000000000
                )
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO active_alarm_sessions (
                    alarm_id, started_at_epoch_ms, solved_count, wrong_attempts,
                    snooze_count_used, original_alarm_volume, status
                ) VALUES (
                    42, 1700000100000, 1, 2, 1, 5, 'RINGING'
                )
                """.trimIndent()
            )
            close()
        }

        // 2. Jalankan migrasi eksplisit v1 -> v2 -> v3 dan validasi skema Room v3
        migrationTestHelper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            AlarmatikaMigrations.MIGRATION_1_2,
            AlarmatikaMigrations.MIGRATION_2_3
        ).close()

        // 3. Buka melalui Room v3 dan pastikan 100% data lama tetap utuh + fade_in default 30 dtk + wake_up_history berfungsi
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.databaseBuilder(context, AlarmatikaDatabase::class.java, dbName)
            .addMigrations(
                AlarmatikaMigrations.MIGRATION_1_2,
                AlarmatikaMigrations.MIGRATION_2_3
            )
            .allowMainThreadQueries()
            .build()
        try {
            val migratedAlarm = db.alarmDao().getById(42L)
            assertNotNull("Data tabel alarms harus 100% utuh", migratedAlarm)
            assertEquals("Bangun Pagi", migratedAlarm!!.label)
            assertEquals(5, migratedAlarm.hour)
            assertEquals(30, migratedAlarm.minute)
            assertEquals(Alarm.DEFAULT_FADE_IN_SECONDS, migratedAlarm.fadeInDurationSeconds)

            val migratedSession = db.activeAlarmSessionDao().getByAlarmId(42L)
            assertNotNull("Data tabel active_alarm_sessions harus 100% utuh", migratedSession)
            assertEquals(1, migratedSession!!.solvedCount)
            assertEquals(2, migratedSession.wrongAttempts)
            assertEquals(1, migratedSession.snoozeCountUsed)

            // 4. Catat riwayat DISMISSED dan MISSED melalui WakeUpHistoryLogger
            val historyRepo = RoomHistoryRepository(db.wakeUpHistoryDao())
            val logger = WakeUpHistoryLogger(historyRepo)

            val alarm = Alarm(
                id = 42L,
                hour = 5,
                minute = 30,
                label = "Bangun Pagi",
                difficulty = DifficultyLevel.SEDANG,
                questionCount = 3
            )
            logger.logSessionEnd(
                active = ActiveRingingAlarm(
                    alarm = alarm,
                    startedAtEpochMs = 1_700_000_000_000L,
                    solvedCount = 3,
                    wrongAttempts = 1,
                    snoozeCountUsed = 1
                ),
                outcome = WakeUpOutcome.DISMISSED,
                completedAtEpochMs = 1_700_000_045_000L
            )
            logger.logSessionEnd(
                active = ActiveRingingAlarm(
                    alarm = alarm,
                    startedAtEpochMs = 1_700_001_000_000L,
                    solvedCount = 0,
                    wrongAttempts = 0,
                    snoozeCountUsed = 0
                ),
                outcome = WakeUpOutcome.MISSED,
                completedAtEpochMs = 1_700_001_900_000L
            )

            val records = historyRepo.observeHistory().first()
            assertEquals(2, records.size)
            // Urutan terbaru ke terlama (DESC)
            assertEquals(WakeUpOutcome.MISSED, records[0].outcome)
            assertEquals(900, records[0].durationSeconds)

            assertEquals(WakeUpOutcome.DISMISSED, records[1].outcome)
            assertEquals(45, records[1].durationSeconds)
            assertEquals(1, records[1].wrongAttempts)
            assertEquals(1, records[1].snoozeCountUsed)
            assertEquals("05:30", records[1].scheduledTimeText)
        } finally {
            db.close()
        }
    }

    @Test
    fun migrate2To3_preservesExistingAlarmsAndDefaultsFadeInTo30Seconds() = runTest {
        val dbName = "alarmatika-migration-v2-v3-test.db"

        migrationTestHelper.createDatabase(dbName, 2).apply {
            execSQL(
                """
                INSERT INTO alarms (
                    id, hour, minute, label, repeat_days_mask, is_enabled, difficulty,
                    question_count, max_snooze_count, snooze_duration_minutes, ringtone_uri,
                    vibrate_enabled, volume_floor_percent, created_at_epoch_ms, updated_at_epoch_ms
                ) VALUES (
                    77, 4, 45, 'Subuh', 127, 1, 'SULIT',
                    4, 1, 5, NULL,
                    1, 100, 1700000000000, 1700000000000
                )
                """.trimIndent()
            )
            close()
        }

        migrationTestHelper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            AlarmatikaMigrations.MIGRATION_2_3
        ).close()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.databaseBuilder(context, AlarmatikaDatabase::class.java, dbName)
            .addMigrations(
                AlarmatikaMigrations.MIGRATION_1_2,
                AlarmatikaMigrations.MIGRATION_2_3
            )
            .allowMainThreadQueries()
            .build()
        try {
            val migrated = db.alarmDao().getById(77L)
            assertNotNull("Alarm v2 harus tetap utuh setelah migrasi ke v3", migrated)
            assertEquals("Subuh", migrated!!.label)
            assertEquals(100, migrated.volumeFloorPercent)
            assertEquals(30, migrated.fadeInDurationSeconds)
        } finally {
            db.close()
        }
    }
}
