package com.alarmatika.app.ui.testchallenge

import androidx.lifecycle.SavedStateHandle
import com.alarmatika.app.domain.math.MathQuestionGenerator
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import com.alarmatika.app.domain.scheduler.NextTriggerCalculator
import com.alarmatika.app.ui.editor.AlarmEditorViewModel
import com.alarmatika.app.ui.list.AlarmListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmListAndEditorViewModelTest {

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
    fun createEditToggleDeleteAndUndoAlarm_updatesRepositoryAndScheduler() = runTest {
        val repo = InMemoryAlarmRepository()
        val scheduler = RecordingAlarmScheduler()
        val calculator = NextTriggerCalculator()

        // 1. Buat alarm lewat AlarmEditorViewModel
        val editorVm = AlarmEditorViewModel(
            savedStateHandle = SavedStateHandle(mapOf(AlarmEditorViewModel.ARG_ALARM_ID to -1L)),
            alarmRepository = repo,
            alarmScheduler = scheduler,
            nextTriggerCalculator = calculator,
            mathQuestionGenerator = MathQuestionGenerator()
        )
        advanceUntilIdle()

        editorVm.updateTime(5, 45)
        editorVm.updateLabel("Bangun Subuh")
        editorVm.toggleRepeatDay(DayOfWeek.MONDAY)
        editorVm.toggleRepeatDay(DayOfWeek.WEDNESDAY)
        editorVm.updateDifficulty(DifficultyLevel.SULIT)
        editorVm.updateQuestionCount(4)
        editorVm.updateMaxSnoozeCount(1)
        editorVm.updateRingtoneUri("content://media/internal/audio/media/42")
        editorVm.updateVibrateEnabled(false)
        editorVm.saveAlarm()
        advanceUntilIdle()

        val saved = repo.observeAlarms().first()
        assertEquals(1, saved.size)
        val created = saved.first()
        assertEquals(5, created.hour)
        assertEquals(45, created.minute)
        assertEquals("Bangun Subuh", created.label)
        assertEquals(DifficultyLevel.SULIT, created.difficulty)
        assertEquals(4, created.questionCount)
        assertEquals(1, created.maxSnoozeCount)
        assertEquals("content://media/internal/audio/media/42", created.ringtoneUri)
        assertFalse(created.vibrateEnabled)
        assertTrue(scheduler.scheduledIds.contains(created.id))

        // 2. Toggle nonaktif & hapus + Undo lewat AlarmListViewModel
        val listVm = AlarmListViewModel(repo, scheduler, calculator)
        advanceUntilIdle()

        listVm.toggleAlarm(created, false)
        advanceUntilIdle()
        assertFalse(repo.getById(created.id)!!.isEnabled)
        assertTrue(scheduler.cancelledIds.contains(created.id))

        listVm.deleteAlarm(repo.getById(created.id)!!)
        advanceUntilIdle()
        assertTrue(repo.observeAlarms().first().isEmpty())

        listVm.undoDelete()
        advanceUntilIdle()
        assertEquals(1, repo.observeAlarms().first().size)
    }

    private class InMemoryAlarmRepository : AlarmRepository {
        private var nextId = 1L
        private val items = MutableStateFlow<List<Alarm>>(emptyList())

        override fun observeAlarms(): Flow<List<Alarm>> = items.map { list ->
            list.sortedWith(compareBy<Alarm> { it.hour }.thenBy { it.minute }.thenBy { it.id })
        }

        override suspend fun getAllAlarms(): List<Alarm> = items.value

        override suspend fun getById(id: Long): Alarm? = items.value.firstOrNull { it.id == id }

        override suspend fun getEnabledAlarms(): List<Alarm> = items.value.filter { it.isEnabled }

        override suspend fun upsert(alarm: Alarm): Long {
            val assignedId = if (alarm.id == 0L) nextId++ else alarm.id
            val stored = alarm.copy(id = assignedId)
            items.value = items.value.filterNot { it.id == assignedId } + stored
            return assignedId
        }

        override suspend fun replaceAllAlarms(alarms: List<Alarm>): List<Alarm> {
            val stored = alarms.map { it.copy(id = nextId++) }
            items.value = stored
            return stored
        }

        override suspend fun setEnabled(id: Long, enabled: Boolean) {
            items.value = items.value.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
        }

        override suspend fun delete(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }
    }

    private class RecordingAlarmScheduler : AlarmScheduler {
        val scheduledIds = mutableListOf<Long>()
        val cancelledIds = mutableListOf<Long>()

        override fun schedule(alarm: Alarm): Long? {
            scheduledIds.add(alarm.id)
            return alarm.updatedAtEpochMs + 60_000L
        }

        override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) = Unit
        override fun scheduleRetrigger(alarmId: Long, delayMs: Long) = Unit

        override fun cancel(alarmId: Long) {
            cancelledIds.add(alarmId)
        }
    }
}
