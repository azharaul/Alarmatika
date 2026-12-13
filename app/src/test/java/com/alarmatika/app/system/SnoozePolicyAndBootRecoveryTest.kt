package com.alarmatika.app.system

import android.content.Intent
import com.alarmatika.app.domain.model.ActiveAlarmSession
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.SessionStatus
import com.alarmatika.app.domain.repository.ActiveSessionRepository
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import com.alarmatika.app.domain.scheduler.SnoozePolicy
import com.alarmatika.app.system.receiver.BootReceiver
import com.alarmatika.app.system.scheduler.AlarmRescheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnoozePolicyAndBootRecoveryTest {

    @Test
    fun snoozePolicy_enforcesZeroOneAndTwoLimitsStrictly() {
        assertFalse(SnoozePolicy.canSnooze(maxSnoozeCount = 0, snoozeCountUsed = 0))
        assertEquals(0, SnoozePolicy.remainingSnoozes(0, 0))

        assertTrue(SnoozePolicy.canSnooze(maxSnoozeCount = 1, snoozeCountUsed = 0))
        assertFalse(SnoozePolicy.canSnooze(maxSnoozeCount = 1, snoozeCountUsed = 1))

        assertTrue(SnoozePolicy.canSnooze(maxSnoozeCount = 2, snoozeCountUsed = 0))
        assertTrue(SnoozePolicy.canSnooze(maxSnoozeCount = 2, snoozeCountUsed = 1))
        assertFalse(SnoozePolicy.canSnooze(maxSnoozeCount = 2, snoozeCountUsed = 2))
        assertEquals(1, SnoozePolicy.remainingSnoozes(2, 1))
        assertEquals(0, SnoozePolicy.remainingSnoozes(2, 2))

        val now = 1_700_000_000_000L
        assertEquals(now + 10 * 60_000L, SnoozePolicy.nextSnoozeTriggerEpochMs(10, now))
    }

    @Test
    fun alarmRescheduler_reconcilesAllEnabledAlarmsAndRecoversInterruptedSessions() = runTest {
        val now = 1_700_000_000_000L
        val alarms = listOf(
            Alarm(id = 1L, hour = 5, minute = 0, isEnabled = true),
            Alarm(id = 2L, hour = 6, minute = 30, isEnabled = true),
            Alarm(id = 3L, hour = 7, minute = 0, isEnabled = false)
        )
        val sessions = mutableMapOf(
            // Sesi aktif terputus 2 menit lalu -> wajib dipulihkan (re-trigger)
            1L to ActiveAlarmSession(
                alarmId = 1L,
                startedAtEpochMs = now - 2 * 60_000L,
                solvedCount = 1,
                snoozeCountUsed = 1,
                status = SessionStatus.RINGING
            ),
            // Sesi basi > 15 menit -> wajib dibersihkan
            2L to ActiveAlarmSession(
                alarmId = 2L,
                startedAtEpochMs = now - 20 * 60_000L,
                status = SessionStatus.RINGING
            )
        )

        val alarmRepo = object : AlarmRepository {
            override fun observeAlarms(): Flow<List<Alarm>> = flowOf(alarms)
            override suspend fun getAllAlarms(): List<Alarm> = alarms
            override suspend fun getById(id: Long): Alarm? = alarms.firstOrNull { it.id == id }
            override suspend fun getEnabledAlarms(): List<Alarm> = alarms.filter { it.isEnabled }
            override suspend fun upsert(alarm: Alarm): Long = alarm.id
            override suspend fun replaceAllAlarms(alarms: List<Alarm>): List<Alarm> = alarms
            override suspend fun setEnabled(id: Long, enabled: Boolean) = Unit
            override suspend fun delete(id: Long) = Unit
        }
        val sessionRepo = object : ActiveSessionRepository {
            override suspend fun getActiveRingingSession(): ActiveAlarmSession? =
                sessions.values.firstOrNull { it.status == SessionStatus.RINGING }
            override suspend fun getByAlarmId(alarmId: Long): ActiveAlarmSession? = sessions[alarmId]
            override suspend fun getAllSessions(): List<ActiveAlarmSession> = sessions.values.toList()
            override suspend fun saveSession(session: ActiveAlarmSession) { sessions[session.alarmId] = session }
            override suspend fun updateProgress(alarmId: Long, solvedCount: Int, wrongAttempts: Int) = Unit
            override suspend fun clearSession(alarmId: Long) { sessions.remove(alarmId) }
            override suspend fun clearAll() { sessions.clear() }
        }

        val scheduledAlarms = mutableListOf<Long>()
        val retriggeredAlarms = mutableListOf<Long>()
        val scheduler = object : AlarmScheduler {
            override fun schedule(alarm: Alarm): Long {
                scheduledAlarms.add(alarm.id)
                return now + 60_000L
            }
            override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) = Unit
            override fun scheduleRetrigger(alarmId: Long, delayMs: Long) {
                retriggeredAlarms.add(alarmId)
            }
            override fun cancel(alarmId: Long) = Unit
        }

        val rescheduler = AlarmRescheduler(alarmRepo, sessionRepo, scheduler)
        val report = rescheduler.reconcileAll(nowEpochMs = now)

        assertEquals(listOf(1L, 2L), scheduledAlarms)
        assertEquals(2, report.rescheduledAlarmCount)
        assertEquals(listOf(1L), retriggeredAlarms)
        assertEquals(1, report.recoveredSessionCount)
        assertEquals(1, report.clearedStaleSessionCount)
        assertFalse("Sesi basi > 15 menit harus dihapus", sessions.containsKey(2L))
        assertTrue("Sesi aktif < 15 menit harus tetap tersimpan", sessions.containsKey(1L))
    }

    @Test
    fun bootReceiver_supportsBootLockedBootTimeSetAndTimezoneChanged() {
        assertTrue(BootReceiver.SUPPORTED_ACTIONS.contains(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(BootReceiver.SUPPORTED_ACTIONS.contains(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        assertTrue(BootReceiver.SUPPORTED_ACTIONS.contains(Intent.ACTION_TIME_CHANGED))
        assertTrue(BootReceiver.SUPPORTED_ACTIONS.contains(Intent.ACTION_TIMEZONE_CHANGED))
    }
}
