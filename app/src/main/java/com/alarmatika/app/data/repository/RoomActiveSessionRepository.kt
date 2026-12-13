package com.alarmatika.app.data.repository

import com.alarmatika.app.data.local.dao.ActiveAlarmSessionDao
import com.alarmatika.app.data.local.entity.toDomain
import com.alarmatika.app.data.local.entity.toEntity
import com.alarmatika.app.domain.model.ActiveAlarmSession
import com.alarmatika.app.domain.repository.ActiveSessionRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomActiveSessionRepository @Inject constructor(
    private val dao: ActiveAlarmSessionDao
) : ActiveSessionRepository {

    override suspend fun getActiveRingingSession(): ActiveAlarmSession? =
        dao.getActiveRingingSession()?.toDomain()

    override suspend fun getByAlarmId(alarmId: Long): ActiveAlarmSession? =
        dao.getByAlarmId(alarmId)?.toDomain()

    override suspend fun getAllSessions(): List<ActiveAlarmSession> =
        dao.getAll().map { it.toDomain() }

    override suspend fun saveSession(session: ActiveAlarmSession) {
        dao.upsert(session.toEntity())
    }

    override suspend fun updateProgress(alarmId: Long, solvedCount: Int, wrongAttempts: Int) {
        dao.updateProgress(alarmId = alarmId, solvedCount = solvedCount, wrongAttempts = wrongAttempts)
    }

    override suspend fun clearSession(alarmId: Long) {
        dao.deleteByAlarmId(alarmId)
    }

    override suspend fun clearAll() {
        dao.deleteAll()
    }
}
