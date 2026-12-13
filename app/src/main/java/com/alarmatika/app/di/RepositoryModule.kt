package com.alarmatika.app.di

import com.alarmatika.app.data.repository.RoomActiveSessionRepository
import com.alarmatika.app.data.repository.RoomAlarmRepository
import com.alarmatika.app.data.repository.RoomHistoryRepository
import com.alarmatika.app.domain.repository.ActiveSessionRepository
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.repository.HistoryRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAlarmRepository(
        impl: RoomAlarmRepository
    ): AlarmRepository

    @Binds
    @Singleton
    abstract fun bindActiveSessionRepository(
        impl: RoomActiveSessionRepository
    ): ActiveSessionRepository

    @Binds
    @Singleton
    abstract fun bindHistoryRepository(
        impl: RoomHistoryRepository
    ): HistoryRepository
}
