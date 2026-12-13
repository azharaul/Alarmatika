package com.alarmatika.app.system.scheduler

import com.alarmatika.app.domain.model.SessionStatus
import com.alarmatika.app.domain.repository.ActiveSessionRepository
import com.alarmatika.app.domain.repository.AlarmRepository
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import com.alarmatika.app.system.audio.AutoTimeoutWatcher
import javax.inject.Inject
import javax.inject.Singleton

data class ReconcileReport(
    val rescheduledAlarmCount: Int,
    val recoveredSessionCount: Int,
    val clearedStaleSessionCount: Int
)

/**
 * Merekonsiliasi seluruh jadwal alarm aktif dan memulihkan sesi yang terputus
 * pasca reboot perangkat, perubahan jam manual, atau perubahan zona waktu.
 */
@Singleton
class AlarmRescheduler @Inject constructor(
    private val alarmRepository: AlarmRepository,
    private val activeSessionRepository: ActiveSessionRepository,
    private val alarmScheduler: AlarmScheduler
) {
    suspend fun reconcileAll(nowEpochMs: Long = System.currentTimeMillis()): ReconcileReport {
        val enabledAlarms = alarmRepository.getEnabledAlarms()
        var rescheduled = 0
        for (alarm in enabledAlarms) {
            if (alarmScheduler.schedule(alarm) != null) {
                rescheduled++
            }
        }

        var recovered = 0
        var clearedStale = 0
        val activeSessions = activeSessionRepository.getAllSessions()
        for (session in activeSessions) {
            val alarm = alarmRepository.getById(session.alarmId)
            if (alarm == null || !alarm.isEnabled) {
                activeSessionRepository.clearSession(session.alarmId)
                clearedStale++
                continue
            }

            when (session.status) {
                SessionStatus.RINGING -> {
                    val remaining = AutoTimeoutWatcher.computeRemainingMs(
                        startedAtEpochMs = session.startedAtEpochMs,
                        nowEpochMs = nowEpochMs
                    )
                    if (remaining > 0L) {
                        alarmScheduler.scheduleRetrigger(
                            alarmId = session.alarmId,
                            delayMs = RECOVERY_RETRIGGER_DELAY_MS
                        )
                        recovered++
                    } else {
                        activeSessionRepository.clearSession(session.alarmId)
                        clearedStale++
                    }
                }
                SessionStatus.SNOOZED -> {
                    val snoozeTriggerMs =
                        nowEpochMs + alarm.snoozeDurationMinutes.coerceAtLeast(1) * 60_000L
                    alarmScheduler.scheduleSnooze(
                        alarmId = session.alarmId,
                        triggerAtEpochMs = snoozeTriggerMs,
                        snoozeCountUsed = session.snoozeCountUsed
                    )
                    recovered++
                }
            }
        }

        return ReconcileReport(
            rescheduledAlarmCount = rescheduled,
            recoveredSessionCount = recovered,
            clearedStaleSessionCount = clearedStale
        )
    }

    companion object {
        const val RECOVERY_RETRIGGER_DELAY_MS = 3_000L
    }
}
