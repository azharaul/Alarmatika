package com.alarmatika.app.domain.scheduler

import com.alarmatika.app.domain.model.Alarm

/**
 * Kontrak penjadwalan alarm eksak (akan diimplementasikan oleh AndroidAlarmScheduler pada TSK-004).
 */
interface AlarmScheduler {
    fun schedule(alarm: Alarm): Long?
    fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int)
    fun scheduleRetrigger(alarmId: Long, delayMs: Long = 5_000L)
    fun cancel(alarmId: Long)
}
