package com.alarmatika.app.domain.repository

import com.alarmatika.app.domain.model.ActiveAlarmSession

interface ActiveSessionRepository {
    suspend fun getActiveRingingSession(): ActiveAlarmSession?
    suspend fun getByAlarmId(alarmId: Long): ActiveAlarmSession?
    suspend fun getAllSessions(): List<ActiveAlarmSession>
    suspend fun saveSession(session: ActiveAlarmSession)
    suspend fun updateProgress(alarmId: Long, solvedCount: Int, wrongAttempts: Int)
    suspend fun clearSession(alarmId: Long)
    suspend fun clearAll()
}
