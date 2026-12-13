package com.alarmatika.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object AlarmatikaMigrations {

    /**
     * Migrasi eksplisit v1 (v1.0-personal: alarms + active_alarm_sessions)
     * ke v2 (v1.1-personal: menambahkan tabel wake_up_history beserta index kronologis)
     * tanpa menghapus atau mengubah data alarm/sesi pengguna yang sudah ada.
     */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `wake_up_history` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `alarm_id` INTEGER NOT NULL,
                    `alarm_label` TEXT NOT NULL,
                    `scheduled_time_text` TEXT NOT NULL,
                    `difficulty` TEXT NOT NULL,
                    `question_count` INTEGER NOT NULL,
                    `wrong_attempts` INTEGER NOT NULL,
                    `snooze_count_used` INTEGER NOT NULL,
                    `duration_seconds` INTEGER NOT NULL,
                    `outcome` TEXT NOT NULL,
                    `completed_at_epoch_ms` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_wake_up_history_completed_at_epoch_ms` ON `wake_up_history` (`completed_at_epoch_ms`)"
            )
        }
    }
}
