package com.alarmatika.app.system.service

import com.alarmatika.app.domain.model.WakeUpHistory
import com.alarmatika.app.domain.model.WakeUpOutcome
import com.alarmatika.app.domain.repository.HistoryRepository
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WakeUpHistoryLogger @Inject constructor(
    private val historyRepository: HistoryRepository
) {
    suspend fun logSessionEnd(
        active: ActiveRingingAlarm,
        outcome: WakeUpOutcome,
        completedAtEpochMs: Long = System.currentTimeMillis()
    ): Long {
        val durationSeconds = ((completedAtEpochMs - active.startedAtEpochMs).coerceAtLeast(0L) / 1_000L).toInt()
        val alarm = active.alarm
        val entry = WakeUpHistory(
            alarmId = alarm.id,
            alarmLabel = alarm.label,
            scheduledTimeText = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute),
            difficulty = alarm.difficulty,
            questionCount = alarm.questionCount,
            wrongAttempts = active.wrongAttempts,
            snoozeCountUsed = active.snoozeCountUsed,
            durationSeconds = durationSeconds,
            outcome = outcome,
            completedAtEpochMs = completedAtEpochMs
        )
        return historyRepository.record(entry)
    }
}
