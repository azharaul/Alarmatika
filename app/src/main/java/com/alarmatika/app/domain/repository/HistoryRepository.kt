package com.alarmatika.app.domain.repository

import com.alarmatika.app.domain.model.WakeUpHistory
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeHistory(): Flow<List<WakeUpHistory>>
    suspend fun getAll(): List<WakeUpHistory>
    suspend fun record(entry: WakeUpHistory): Long
    suspend fun clearAll()
}
