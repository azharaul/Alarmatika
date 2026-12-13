package com.alarmatika.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.alarmatika.app.data.local.dao.ActiveAlarmSessionDao
import com.alarmatika.app.data.local.dao.AlarmDao
import com.alarmatika.app.data.local.entity.ActiveAlarmSessionEntity
import com.alarmatika.app.data.local.entity.AlarmEntity

@Database(
    entities = [
        AlarmEntity::class,
        ActiveAlarmSessionEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AlarmatikaDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun activeAlarmSessionDao(): ActiveAlarmSessionDao

    companion object {
        const val DATABASE_NAME = "alarmatika.db"
    }
}
