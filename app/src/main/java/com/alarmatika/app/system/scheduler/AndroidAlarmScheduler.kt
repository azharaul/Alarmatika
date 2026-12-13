package com.alarmatika.app.system.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.alarmatika.app.MainActivity
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.scheduler.AlarmScheduler
import com.alarmatika.app.domain.scheduler.NextTriggerCalculator
import com.alarmatika.app.system.receiver.AlarmReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Penjadwal alarm eksak berbasis [AlarmManager.setAlarmClock] agar menembus Doze Mode Android 8-15.
 */
@Singleton
class AndroidAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val nextTriggerCalculator: NextTriggerCalculator
) : AlarmScheduler {

    private val alarmManager: AlarmManager
        get() = context.getSystemService(AlarmManager::class.java)

    override fun schedule(alarm: Alarm): Long? {
        if (!alarm.isEnabled || alarm.id <= 0L) {
            if (alarm.id > 0L) cancel(alarm.id)
            return null
        }

        val triggerAtEpochMs = nextTriggerCalculator.calculateNextTriggerEpochMs(alarm)
        scheduleAlarmClockInternal(
            triggerAtEpochMs = triggerAtEpochMs,
            operation = buildReceiverPendingIntent(
                alarmId = alarm.id,
                action = AlarmIntents.ACTION_ALARM_TRIGGER,
                requestCode = requestCodeForMain(alarm.id),
                triggerType = AlarmIntents.TRIGGER_TYPE_SCHEDULED,
                snoozeCountUsed = 0
            ),
            showIntent = buildShowIntent(alarm.id)
        )
        return triggerAtEpochMs
    }

    override fun scheduleSnooze(alarmId: Long, triggerAtEpochMs: Long, snoozeCountUsed: Int) {
        if (alarmId <= 0L) return
        scheduleAlarmClockInternal(
            triggerAtEpochMs = triggerAtEpochMs,
            operation = buildReceiverPendingIntent(
                alarmId = alarmId,
                action = AlarmIntents.ACTION_ALARM_SNOOZE_TRIGGER,
                requestCode = requestCodeForSnooze(alarmId),
                triggerType = AlarmIntents.TRIGGER_TYPE_SNOOZE,
                snoozeCountUsed = snoozeCountUsed
            ),
            showIntent = buildShowIntent(alarmId)
        )
    }

    override fun scheduleRetrigger(alarmId: Long, delayMs: Long) {
        if (alarmId <= 0L) return
        val triggerAtMs = System.currentTimeMillis() + delayMs.coerceAtLeast(1_000L)
        scheduleAlarmClockInternal(
            triggerAtEpochMs = triggerAtMs,
            operation = buildReceiverPendingIntent(
                alarmId = alarmId,
                action = AlarmIntents.ACTION_ALARM_RETRIGGER,
                requestCode = requestCodeForRetrigger(alarmId),
                triggerType = AlarmIntents.TRIGGER_TYPE_RETRIGGER,
                snoozeCountUsed = 0
            ),
            showIntent = buildShowIntent(alarmId)
        )
    }

    override fun cancel(alarmId: Long) {
        if (alarmId <= 0L) return
        val manager = alarmManager
        listOf(
            requestCodeForMain(alarmId) to AlarmIntents.ACTION_ALARM_TRIGGER,
            requestCodeForSnooze(alarmId) to AlarmIntents.ACTION_ALARM_SNOOZE_TRIGGER,
            requestCodeForRetrigger(alarmId) to AlarmIntents.ACTION_ALARM_RETRIGGER
        ).forEach { (reqCode, action) ->
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                this.action = action
                putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
            }
            val pending = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                manager.cancel(pending)
                pending.cancel()
            }
        }
    }

    private fun scheduleAlarmClockInternal(
        triggerAtEpochMs: Long,
        operation: PendingIntent,
        showIntent: PendingIntent
    ) {
        val manager = alarmManager
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            try {
                val info = AlarmManager.AlarmClockInfo(triggerAtEpochMs, showIntent)
                manager.setAlarmClock(info, operation)
                return
            } catch (_: SecurityException) {
                // Fallback aman jika izin exact alarm dicabut mendadak
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, operation)
    }

    private fun buildReceiverPendingIntent(
        alarmId: Long,
        action: String,
        requestCode: Int,
        triggerType: String,
        snoozeCountUsed: Int
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = action
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmIntents.EXTRA_TRIGGER_TYPE, triggerType)
            putExtra(AlarmIntents.EXTRA_SNOOZE_COUNT_USED, snoozeCountUsed)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildShowIntent(alarmId: Long): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getActivity(
            context,
            requestCodeForShow(alarmId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        internal fun requestCodeForMain(alarmId: Long): Int = (alarmId * 10L + 1L).toInt()
        internal fun requestCodeForSnooze(alarmId: Long): Int = (alarmId * 10L + 2L).toInt()
        internal fun requestCodeForRetrigger(alarmId: Long): Int = (alarmId * 10L + 3L).toInt()
        internal fun requestCodeForShow(alarmId: Long): Int = (alarmId * 10L + 4L).toInt()
    }
}
