package com.alarmatika.app.system

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alarmatika.app.data.local.AlarmatikaDatabase
import com.alarmatika.app.data.repository.RoomActiveSessionRepository
import com.alarmatika.app.domain.model.ActiveAlarmSession
import com.alarmatika.app.domain.model.SessionStatus
import com.alarmatika.app.system.service.AlarmCollisionQueue
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
class ActiveSessionAndCollisionTest {

    private lateinit var database: AlarmatikaDatabase
    private lateinit var repository: RoomActiveSessionRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AlarmatikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomActiveSessionRepository(database.activeAlarmSessionDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun activeSessionPersistence_preservesSolvedCountWrongAttemptsAndSnoozeAcrossRestores() = runTest {
        val initial = ActiveAlarmSession(
            alarmId = 10L,
            startedAtEpochMs = 1_700_000_000_000L,
            solvedCount = 1,
            wrongAttempts = 2,
            snoozeCountUsed = 1,
            originalAlarmVolume = 6,
            status = SessionStatus.RINGING
        )
        repository.saveSession(initial)

        repository.updateProgress(alarmId = 10L, solvedCount = 2, wrongAttempts = 3)

        val restored = repository.getByAlarmId(10L)
        assertNotNull(restored)
        assertEquals(1_700_000_000_000L, restored!!.startedAtEpochMs)
        assertEquals(2, restored.solvedCount)
        assertEquals(3, restored.wrongAttempts)
        assertEquals(1, restored.snoozeCountUsed)
        assertEquals(6, restored.originalAlarmVolume)
        assertEquals(SessionStatus.RINGING, restored.status)

        val activeRinging = repository.getActiveRingingSession()
        assertEquals(10L, activeRinging?.alarmId)

        repository.clearSession(10L)
        assertNull(repository.getByAlarmId(10L))
    }

    @Test
    fun collisionQueue_preventsSimultaneousMediaPlayersAndDrainsDeterministically() {
        val queue = AlarmCollisionQueue()

        // Alarm 1 mulai duluan
        val d1 = queue.onIncomingTrigger(alarmId = 1L)
        assertEquals(AlarmCollisionQueue.EnqueueDecision.StartImmediately, d1)
        assertEquals(1L, queue.currentActiveId())

        // Re-trigger alarm yang sama tidak membuat entri antrean baru
        val d1Again = queue.onIncomingTrigger(alarmId = 1L)
        assertEquals(AlarmCollisionQueue.EnqueueDecision.AlreadyActiveSameAlarm, d1Again)
        assertEquals(0, queue.pendingCount())

        // Alarm 2 dan 3 jatuh pada menit yang sama -> masuk antrean berurutan
        val d2 = queue.onIncomingTrigger(alarmId = 2L, snoozeCountUsed = 1)
        assertTrue(d2 is AlarmCollisionQueue.EnqueueDecision.QueuedBehind)
        assertEquals(1, (d2 as AlarmCollisionQueue.EnqueueDecision.QueuedBehind).queuePosition)

        val d3 = queue.onIncomingTrigger(alarmId = 3L)
        assertEquals(2, (d3 as AlarmCollisionQueue.EnqueueDecision.QueuedBehind).queuePosition)

        // Duplikat Alarm 2 tidak digandakan
        val d2Dup = queue.onIncomingTrigger(alarmId = 2L)
        assertEquals(1, (d2Dup as AlarmCollisionQueue.EnqueueDecision.QueuedBehind).queuePosition)
        assertEquals(2, queue.pendingCount())

        // Alarm 1 selesai -> Alarm 2 langsung aktif
        val nextAfter1 = queue.onActiveFinished(1L)
        assertEquals(2L, nextAfter1?.alarmId)
        assertEquals(1, nextAfter1?.snoozeCountUsed)
        assertEquals(2L, queue.currentActiveId())

        // Alarm 2 selesai -> Alarm 3 aktif
        val nextAfter2 = queue.onActiveFinished(2L)
        assertEquals(3L, nextAfter2?.alarmId)
        assertEquals(3L, queue.currentActiveId())

        // Alarm 3 selesai -> kosong
        assertNull(queue.onActiveFinished(3L))
        assertNull(queue.currentActiveId())
    }
}
