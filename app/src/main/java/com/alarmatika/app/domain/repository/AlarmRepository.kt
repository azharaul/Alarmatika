package com.alarmatika.app.domain.repository

import com.alarmatika.app.domain.model.Alarm
import kotlinx.coroutines.flow.Flow

interface AlarmRepository {
    fun observeAlarms(): Flow<List<Alarm>>
    suspend fun getAllAlarms(): List<Alarm>
    suspend fun getById(id: Long): Alarm?
    suspend fun getEnabledAlarms(): List<Alarm>
    suspend fun upsert(alarm: Alarm): Long
    suspend fun replaceAllAlarms(alarms: List<Alarm>): List<Alarm>
    suspend fun setEnabled(id: Long, enabled: Boolean)
    suspend fun delete(id: Long)
}
