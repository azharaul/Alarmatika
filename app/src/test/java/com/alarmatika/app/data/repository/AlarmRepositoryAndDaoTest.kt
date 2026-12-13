package com.alarmatika.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alarmatika.app.data.local.AlarmatikaDatabase
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.DifficultyLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AlarmRepositoryAndDaoTest {

    private lateinit var database: AlarmatikaDatabase
    private lateinit var repository: RoomAlarmRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AlarmatikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomAlarmRepository(database.alarmDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertAndReadById_preservesAllAlarmFields() = runTest {
        val createdId = repository.upsert(
            Alarm(
                hour = 5,
                minute = 30,
                label = "Bangun Kerja",
                repeatDaysMask = 0b0011111,
                isEnabled = true,
                difficulty = DifficultyLevel.SULIT,
                questionCount = 4,
                maxSnoozeCount = 1,
                snoozeDurationMinutes = 7,
                ringtoneUri = "content://media/internal/audio/media/42",
                vibrateEnabled = true,
                volumeFloorPercent = 75
            )
        )

        assertTrue(createdId > 0L)
        val loaded = repository.getById(createdId)
        assertNotNull(loaded)
        assertEquals(5, loaded!!.hour)
        assertEquals(30, loaded.minute)
        assertEquals("Bangun Kerja", loaded.label)
        assertEquals(0b0011111, loaded.repeatDaysMask)
        assertTrue(loaded.isEnabled)
        assertEquals(DifficultyLevel.SULIT, loaded.difficulty)
        assertEquals(4, loaded.questionCount)
        assertEquals(1, loaded.maxSnoozeCount)
        assertEquals(7, loaded.snoozeDurationMinutes)
        assertEquals("content://media/internal/audio/media/42", loaded.ringtoneUri)
        assertTrue(loaded.vibrateEnabled)
        assertEquals(75, loaded.volumeFloorPercent)
    }

    @Test
    fun observeAlarms_ordersByHourAndMinuteAscending() = runTest {
        repository.upsert(Alarm(hour = 7, minute = 15, label = "Siang"))
        repository.upsert(Alarm(hour = 5, minute = 45, label = "Subuh"))
        repository.upsert(Alarm(hour = 5, minute = 10, label = "Paling Awal"))

        val alarms = repository.observeAlarms().first()
        assertEquals(listOf("Paling Awal", "Subuh", "Siang"), alarms.map { it.label })
    }

    @Test
    fun upsertExistingAlarm_updatesRowWithoutDuplicating() = runTest {
        val id = repository.upsert(
            Alarm(hour = 6, minute = 0, label = "Awal", difficulty = DifficultyLevel.MUDAH)
        )
        val existing = repository.getById(id)!!

        val updatedId = repository.upsert(
            existing.copy(
                hour = 6,
                minute = 30,
                label = "Diperbarui",
                difficulty = DifficultyLevel.SEDANG,
                questionCount = 5
            )
        )

        assertEquals(id, updatedId)
        val all = repository.observeAlarms().first()
        assertEquals(1, all.size)
        assertEquals("Diperbarui", all.single().label)
        assertEquals(30, all.single().minute)
        assertEquals(DifficultyLevel.SEDANG, all.single().difficulty)
        assertEquals(5, all.single().questionCount)
    }

    @Test
    fun setEnabledAndDelete_updatesEnabledListAndRemovesRow() = runTest {
        val idA = repository.upsert(Alarm(hour = 5, minute = 0, label = "A", isEnabled = true))
        val idB = repository.upsert(Alarm(hour = 6, minute = 0, label = "B", isEnabled = true))

        repository.setEnabled(idA, false)

        val disabledA = repository.getById(idA)!!
        assertFalse(disabledA.isEnabled)

        val enabled = repository.getEnabledAlarms()
        assertEquals(listOf(idB), enabled.map { it.id })

        repository.delete(idB)
        assertNull(repository.getById(idB))
        assertEquals(listOf(idA), repository.observeAlarms().first().map { it.id })
    }
}
