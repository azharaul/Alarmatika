package com.alarmatika.app.di

import android.content.Context
import androidx.room.Room
import com.alarmatika.app.data.local.AlarmatikaDatabase
import com.alarmatika.app.data.local.AlarmatikaMigrations
import com.alarmatika.app.data.local.dao.ActiveAlarmSessionDao
import com.alarmatika.app.data.local.dao.AlarmDao
import com.alarmatika.app.data.local.dao.WakeUpHistoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAlarmatikaDatabase(
        @ApplicationContext context: Context
    ): AlarmatikaDatabase = Room.databaseBuilder(
        context,
        AlarmatikaDatabase::class.java,
        AlarmatikaDatabase.DATABASE_NAME
    )
        .addMigrations(
            AlarmatikaMigrations.MIGRATION_1_2,
            AlarmatikaMigrations.MIGRATION_2_3
        )
        .build()

    @Provides
    fun provideAlarmDao(database: AlarmatikaDatabase): AlarmDao = database.alarmDao()

    @Provides
    fun provideActiveAlarmSessionDao(database: AlarmatikaDatabase): ActiveAlarmSessionDao =
        database.activeAlarmSessionDao()

    @Provides
    fun provideWakeUpHistoryDao(database: AlarmatikaDatabase): WakeUpHistoryDao =
        database.wakeUpHistoryDao()
}
