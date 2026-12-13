package com.alarmatika.app.system.service

import com.alarmatika.app.domain.model.ActiveAlarmSession
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.model.SessionStatus
import com.alarmatika.app.domain.scheduler.SnoozePolicy
import com.alarmatika.app.system.scheduler.AlarmIntents

data class ResolvedSessionStart(
    val startedAtEpochMs: Long,
    val solvedCount: Int,
    val wrongAttempts: Int,
    val snoozeCountUsed: Int,
    val previouslySavedOriginalVolume: Int?
)

/**
 * Kebijakan deterministik untuk memulai ulang sesi alarm (scheduled, snooze, maupun re-trigger
 * pasca force-close) agar timeout 15 menit dan kuota snooze tidak pernah rusak oleh sesi lama.
 */
object AlarmSessionPolicy {

    fun resolveSessionStart(
        triggerType: String,
        existingSession: ActiveAlarmSession?,
        incomingSnoozeCount: Int,
        nowEpochMs: Long
    ): ResolvedSessionStart {
        return when {
            triggerType == AlarmIntents.TRIGGER_TYPE_RETRIGGER &&
                existingSession != null &&
                existingSession.status == SessionStatus.RINGING -> {
                ResolvedSessionStart(
                    startedAtEpochMs = existingSession.startedAtEpochMs,
                    solvedCount = existingSession.solvedCount,
                    wrongAttempts = existingSession.wrongAttempts,
                    snoozeCountUsed = maxOf(existingSession.snoozeCountUsed, incomingSnoozeCount),
                    previouslySavedOriginalVolume = existingSession.originalAlarmVolume
                )
            }

            triggerType == AlarmIntents.TRIGGER_TYPE_SNOOZE ||
                existingSession?.status == SessionStatus.SNOOZED -> {
                // Bangun dari snooze memulai episode bunyi baru -> reset startedAtEpochMs
                // agar AutoTimeoutWatcher tidak langsung menutup alarm saat snooze >= 15 menit.
                ResolvedSessionStart(
                    startedAtEpochMs = nowEpochMs,
                    solvedCount = existingSession?.solvedCount ?: 0,
                    wrongAttempts = existingSession?.wrongAttempts ?: 0,
                    snoozeCountUsed = maxOf(existingSession?.snoozeCountUsed ?: 0, incomingSnoozeCount),
                    previouslySavedOriginalVolume = existingSession?.originalAlarmVolume
                )
            }

            else -> {
                // Pemicu jadwal baru (TRIGGER_TYPE_SCHEDULED) selalu mulai sesi bersih
                // agar sesi sisa dari hari sebelumnya tidak memicu auto-timeout instan.
                ResolvedSessionStart(
                    startedAtEpochMs = nowEpochMs,
                    solvedCount = 0,
                    wrongAttempts = 0,
                    snoozeCountUsed = incomingSnoozeCount.coerceAtLeast(0),
                    previouslySavedOriginalVolume = null
                )
            }
        }
    }

    fun canAcceptSnooze(alarm: Alarm, snoozeCountUsed: Int): Boolean =
        SnoozePolicy.canSnooze(alarm, snoozeCountUsed)
}
