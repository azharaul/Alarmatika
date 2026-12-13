package com.alarmatika.app.system.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.alarmatika.app.system.scheduler.AlarmIntents
import com.alarmatika.app.system.service.AlarmRingingService

/**
 * Menerima pemicu exact alarm (utama, snooze, maupun anti-force-close re-trigger)
 * lalu segera memulai [AlarmRingingService] sebagai Foreground Service.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val alarmId = intent.getLongExtra(AlarmIntents.EXTRA_ALARM_ID, -1L)
        if (alarmId <= 0L) return

        val triggerType = intent.getStringExtra(AlarmIntents.EXTRA_TRIGGER_TYPE)
            ?: when (action) {
                AlarmIntents.ACTION_ALARM_SNOOZE_TRIGGER -> AlarmIntents.TRIGGER_TYPE_SNOOZE
                AlarmIntents.ACTION_ALARM_RETRIGGER -> AlarmIntents.TRIGGER_TYPE_RETRIGGER
                else -> AlarmIntents.TRIGGER_TYPE_SCHEDULED
            }
        val snoozeCountUsed = intent.getIntExtra(AlarmIntents.EXTRA_SNOOZE_COUNT_USED, 0)

        val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
            this.action = AlarmIntents.ACTION_SERVICE_START
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmIntents.EXTRA_TRIGGER_TYPE, triggerType)
            putExtra(AlarmIntents.EXTRA_SNOOZE_COUNT_USED, snoozeCountUsed)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            AlarmIntents.ACTION_ALARM_TRIGGER,
            AlarmIntents.ACTION_ALARM_SNOOZE_TRIGGER,
            AlarmIntents.ACTION_ALARM_RETRIGGER
        )
    }
}
