package com.alarmatika.app.ui.history

import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.domain.model.WakeUpHistory
import com.alarmatika.app.domain.model.WakeUpOutcome
import com.alarmatika.app.domain.repository.HistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun emptyHistory_producesZeroStatsAndEmptyEntries() = runTest {
        val repo = InMemoryHistoryRepository(emptyList())
        val viewModel = HistoryViewModel(repo)
        val collectJob = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.entries.isEmpty())
        assertEquals(0, state.stats.totalDismissed)
        assertNull(state.stats.averageDurationSeconds)
        assertEquals(0, state.stats.missedCount)

        collectJob.cancel()
    }

    @Test
    fun populatedHistory_computesExactStatsMatchingActualRows() = runTest {
        val entries = listOf(
            WakeUpHistory(
                id = 3L,
                alarmId = 10L,
                alarmLabel = "Subuh",
                scheduledTimeText = "04:45",
                difficulty = DifficultyLevel.SEDANG,
                questionCount = 3,
                wrongAttempts = 1,
                snoozeCountUsed = 0,
                durationSeconds = 90,
                outcome = WakeUpOutcome.DISMISSED,
                completedAtEpochMs = 3_000_000L
            ),
            WakeUpHistory(
                id = 2L,
                alarmId = 11L,
                alarmLabel = "Kuliah",
                scheduledTimeText = "06:30",
                difficulty = DifficultyLevel.SULIT,
                questionCount = 4,
                wrongAttempts = 0,
                snoozeCountUsed = 1,
                durationSeconds = 900,
                outcome = WakeUpOutcome.MISSED,
                completedAtEpochMs = 2_000_000L
            ),
            WakeUpHistory(
                id = 1L,
                alarmId = 10L,
                alarmLabel = "Subuh",
                scheduledTimeText = "04:45",
                difficulty = DifficultyLevel.MUDAH,
                questionCount = 2,
                wrongAttempts = 0,
                snoozeCountUsed = 0,
                durationSeconds = 30,
                outcome = WakeUpOutcome.DISMISSED,
                completedAtEpochMs = 1_000_000L
            )
        )
        val repo = InMemoryHistoryRepository(entries)
        val viewModel = HistoryViewModel(repo)
        val collectJob = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(3, state.entries.size)
        // Rata-rata durasi dihitung dari sesi DISMISSED: (90 + 30) / 2 = 60 detik
        assertEquals(2, state.stats.totalDismissed)
        assertEquals(60, state.stats.averageDurationSeconds)
        assertEquals(1, state.stats.missedCount)
        assertEquals("1\u00A0mnt", HistoryViewModel.formatDurationShort(60))
        assertEquals("1\u00A0mnt 15\u00A0dtk", HistoryViewModel.formatDurationShort(75))
        assertEquals("42\u00A0dtk", HistoryViewModel.formatDurationShort(42))

        viewModel.clearAllHistory()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.entries.isEmpty())
        assertEquals(0, viewModel.uiState.value.stats.totalDismissed)

        collectJob.cancel()
    }

    private class InMemoryHistoryRepository(initial: List<WakeUpHistory>) : HistoryRepository {
        private val state = MutableStateFlow(initial)

        override fun observeHistory(): Flow<List<WakeUpHistory>> = state
        override suspend fun getAll(): List<WakeUpHistory> = state.value
        override suspend fun record(entry: WakeUpHistory): Long {
            val nextId = (state.value.maxOfOrNull { it.id } ?: 0L) + 1L
            state.value = listOf(entry.copy(id = nextId)) + state.value
            return nextId
        }

        override suspend fun clearAll() {
            state.value = emptyList()
        }
    }
}
