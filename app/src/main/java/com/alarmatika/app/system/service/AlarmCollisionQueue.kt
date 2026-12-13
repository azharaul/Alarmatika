package com.alarmatika.app.system.service

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Antrean deterministik untuk mencegah dua MediaPlayer berbunyi tumpang tindih
 * saat dua alarm jatuh pada menit yang sama.
 */
@Singleton
class AlarmCollisionQueue @Inject constructor() {

    private var activeAlarmId: Long? = null
    private val pendingQueue = ArrayDeque<QueuedTrigger>()

    data class QueuedTrigger(
        val alarmId: Long,
        val snoozeCountUsed: Int = 0
    )

    sealed interface EnqueueDecision {
        data object StartImmediately : EnqueueDecision
        data object AlreadyActiveSameAlarm : EnqueueDecision
        data class QueuedBehind(val currentActiveAlarmId: Long, val queuePosition: Int) : EnqueueDecision
    }

    @Synchronized
    fun onIncomingTrigger(alarmId: Long, snoozeCountUsed: Int = 0): EnqueueDecision {
        val current = activeAlarmId
        if (current == null) {
            activeAlarmId = alarmId
            return EnqueueDecision.StartImmediately
        }
        if (current == alarmId) {
            return EnqueueDecision.AlreadyActiveSameAlarm
        }
        val existingIdx = pendingQueue.indexOfFirst { it.alarmId == alarmId }
        if (existingIdx >= 0) {
            return EnqueueDecision.QueuedBehind(current, existingIdx + 1)
        }
        pendingQueue.addLast(QueuedTrigger(alarmId = alarmId, snoozeCountUsed = snoozeCountUsed))
        return EnqueueDecision.QueuedBehind(current, pendingQueue.size)
    }

    @Synchronized
    fun onActiveFinished(finishedAlarmId: Long): QueuedTrigger? {
        if (activeAlarmId == finishedAlarmId) {
            activeAlarmId = null
        }
        val next = pendingQueue.removeFirstOrNull()
        if (next != null) {
            activeAlarmId = next.alarmId
        }
        return next
    }

    @Synchronized
    fun currentActiveId(): Long? = activeAlarmId

    @Synchronized
    fun pendingCount(): Int = pendingQueue.size

    @Synchronized
    fun clear() {
        activeAlarmId = null
        pendingQueue.clear()
    }
}
