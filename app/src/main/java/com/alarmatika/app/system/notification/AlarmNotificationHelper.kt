package com.alarmatika.app.system.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.alarmatika.app.MainActivity
import com.alarmatika.app.R
import com.alarmatika.app.system.scheduler.AlarmIntents
import com.alarmatika.app.ui.challenge.AlarmChallengeActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val notificationManager: NotificationManager
        get() = context.getSystemService(NotificationManager::class.java)

    fun ensureChannelsCreated() {
        val ringingChannel = NotificationChannel(
            CHANNEL_ALARM_RINGING,
            "Alarm Berbunyi",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifikasi layar penuh saat alarm matematika aktif berbunyi."
            setSound(null, null) // Audio dikelola langsung oleh AlarmRingingService di STREAM_ALARM
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }

        val missedChannel = NotificationChannel(
            CHANNEL_MISSED_ALARM,
            "Alarm Terlewat (Missed Alarm)",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pemberitahuan ketika alarm berhenti otomatis setelah 15 menit tanpa interaksi."
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        notificationManager.createNotificationChannels(listOf(ringingChannel, missedChannel))
    }

    fun buildRingingNotification(
        alarmId: Long,
        alarmLabel: String,
        timeText: String,
        includeFullScreenIntent: Boolean = true
    ): Notification {
        ensureChannelsCreated()

        val fullScreenIntent = Intent(context, AlarmChallengeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmIntents.EXTRA_ALARM_ID, alarmId)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            (alarmId * 100L + 7L).toInt(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (alarmLabel.isNotBlank()) "$timeText, $alarmLabel" else "Alarm $timeText"

        val builder = NotificationCompat.Builder(context, CHANNEL_ALARM_RINGING)
            .setSmallIcon(R.drawable.ic_notification_alarm)
            .setContentTitle(title)
            .setContentText("Selesaikan soal matematika untuk mematikan alarm")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)

        if (includeFullScreenIntent) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        return builder.build()
    }

    fun showMissedAlarmNotification(
        alarmId: Long,
        alarmLabel: String,
        timeText: String
    ) {
        ensureChannelsCreated()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            (alarmId * 100L + 9L).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val labelSuffix = if (alarmLabel.isNotBlank()) " ($alarmLabel)" else ""
        val notification = NotificationCompat.Builder(context, CHANNEL_MISSED_ALARM)
            .setSmallIcon(R.drawable.ic_notification_alarm)
            .setContentTitle("Alarm Terlewat $timeText$labelSuffix")
            .setContentText("Alarm berhenti otomatis setelah 15 menit tanpa interaksi.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            notificationManager.notify(MISSED_NOTIFICATION_BASE_ID + alarmId.toInt(), notification)
        }
    }

    companion object {
        const val CHANNEL_ALARM_RINGING = "alarmatika_ringing"
        const val CHANNEL_MISSED_ALARM = "alarmatika_missed"
        const val FOREGROUND_NOTIFICATION_ID = 4101
        private const val MISSED_NOTIFICATION_BASE_ID = 5000
    }
}
