package com.alarmatika.app.data.repository

import com.alarmatika.app.data.local.dao.AlarmDao
import com.alarmatika.app.data.local.entity.toDomain
import com.alarmatika.app.data.local.entity.toEntity
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.repository.AlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomAlarmRepository @Inject constructor(
    private val alarmDao: AlarmDao
) : AlarmRepository {

    override fun observeAlarms(): Flow<List<Alarm>> =
        alarmDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getAllAlarms(): List<Alarm> =
        alarmDao.getAll().map { it.toDomain() }

    override suspend fun getById(id: Long): Alarm? =
        alarmDao.getById(id)?.toDomain()

    override suspend fun getEnabledAlarms(): List<Alarm> =
        alarmDao.getEnabledAlarms().map { it.toDomain() }

    override suspend fun upsert(alarm: Alarm): Long {
        val now = System.currentTimeMillis()
        val normalized = if (alarm.id == 0L) {
            alarm.copy(createdAtEpochMs = now, updatedAtEpochMs = now)
        } else {
            alarm.copy(updatedAtEpochMs = now)
        }
        val rowId = alarmDao.upsert(normalized.toEntity())
        return if (rowId == -1L) alarm.id else rowId
    }

    override suspend fun replaceAllAlarms(alarms: List<Alarm>): List<Alarm> {
        val now = System.currentTimeMillis()
        val entities = alarms.map { alarm ->
            alarm.copy(
                id = 0L,
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            ).toEntity()
        }
        return alarmDao.replaceAll(entities).map { it.toDomain() }
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        alarmDao.setEnabled(
            id = id,
            enabled = enabled,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    override suspend fun delete(id: Long) {
        alarmDao.deleteById(id)
    }
}
