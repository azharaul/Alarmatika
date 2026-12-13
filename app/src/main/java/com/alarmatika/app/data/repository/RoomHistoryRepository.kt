package com.alarmatika.app.data.repository

import com.alarmatika.app.data.local.dao.WakeUpHistoryDao
import com.alarmatika.app.data.local.entity.toDomain
import com.alarmatika.app.data.local.entity.toEntity
import com.alarmatika.app.domain.model.WakeUpHistory
import com.alarmatika.app.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomHistoryRepository @Inject constructor(
    private val dao: WakeUpHistoryDao
) : HistoryRepository {

    override fun observeHistory(): Flow<List<WakeUpHistory>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getAll(): List<WakeUpHistory> =
        dao.getAll().map { it.toDomain() }

    override suspend fun record(entry: WakeUpHistory): Long =
        dao.insert(entry.toEntity())

    override suspend fun clearAll() {
        dao.deleteAll()
    }
}
