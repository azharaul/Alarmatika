package com.alarmatika.app.domain.scheduler

import com.alarmatika.app.domain.model.Alarm

/**
 * Aturan kebijakan Snooze opsional per alarm (Mati = 0, Maks 1x, atau Maks 2x).
 */
object SnoozePolicy {

    fun canSnooze(maxSnoozeCount: Int, snoozeCountUsed: Int): Boolean {
        val cappedMax = maxSnoozeCount.coerceIn(0, Alarm.MAX_SNOOZE_LIMIT)
        return cappedMax > 0 && snoozeCountUsed < cappedMax
    }

    fun canSnooze(alarm: Alarm, snoozeCountUsed: Int): Boolean =
        canSnooze(alarm.maxSnoozeCount, snoozeCountUsed)

    fun remainingSnoozes(maxSnoozeCount: Int, snoozeCountUsed: Int): Int {
        val cappedMax = maxSnoozeCount.coerceIn(0, Alarm.MAX_SNOOZE_LIMIT)
        return (cappedMax - snoozeCountUsed).coerceAtLeast(0)
    }

    fun nextSnoozeTriggerEpochMs(
        snoozeDurationMinutes: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long {
        val safeMinutes = snoozeDurationMinutes.coerceAtLeast(1)
        return nowEpochMs + safeMinutes * 60_000L
    }
}
