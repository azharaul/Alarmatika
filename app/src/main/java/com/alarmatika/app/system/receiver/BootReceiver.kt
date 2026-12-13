package com.alarmatika.app.system.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.alarmatika.app.system.scheduler.AlarmRescheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Menerima event reboot, perubahan jam/zona waktu, pembaruan paket, serta pemulihan izin
 * Exact Alarm untuk menjadwalkan ulang 100% alarm aktif secara otomatis.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var alarmRescheduler: AlarmRescheduler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                alarmRescheduler.reconcileAll()
            } catch (_: Exception) {
                // Jangan crash receiver bila storage masih terkunci di Direct Boot
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED_COMPAT =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED_COMPAT
        )
    }
}
