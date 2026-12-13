package com.alarmatika.app.domain.scheduler

import com.alarmatika.app.domain.model.Alarm
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementasi sementara untuk TSK-003 sebelum AndroidAlarmScheduler berbasis AlarmManager aktif di TSK-004.
 */
@Singleton
class NoOpAlarmScheduler @Inject constructor(
    private val nextTriggerCalculator: NextTriggerCalculator
) : AlarmScheduler {
    override fun schedule(alarm: Alarm): Long? {
        if (!alarm.isEnabled) return null
        return nextTriggerCalculator.calculateNextTriggerEpochMs(alarm)
    }

    override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) = Unit

    override fun scheduleRetrigger(alarmId: Long, delayMs: Long) = Unit

    override fun cancel(alarmId: Long) = Unit
}
