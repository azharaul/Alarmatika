package com.alarmatika.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.alarmatika.app.data.local.dao.ActiveAlarmSessionDao
import com.alarmatika.app.data.local.dao.AlarmDao
import com.alarmatika.app.data.local.dao.WakeUpHistoryDao
import com.alarmatika.app.data.local.entity.ActiveAlarmSessionEntity
import com.alarmatika.app.data.local.entity.AlarmEntity
import com.alarmatika.app.data.local.entity.WakeUpHistoryEntity

@Database(
    entities = [
        AlarmEntity::class,
        ActiveAlarmSessionEntity::class,
        WakeUpHistoryEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AlarmatikaDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun activeAlarmSessionDao(): ActiveAlarmSessionDao
    abstract fun wakeUpHistoryDao(): WakeUpHistoryDao

    companion object {
        const val DATABASE_NAME = "alarmatika.db"
    }
}
