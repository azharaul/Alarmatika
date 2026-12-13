package com.alarmatika.app.system

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.alarmatika.app.domain.model.Alarm
import com.alarmatika.app.domain.scheduler.NextTriggerCalculator
import com.alarmatika.app.system.notification.AlarmNotificationHelper
import com.alarmatika.app.system.receiver.AlarmReceiver
import com.alarmatika.app.system.scheduler.AlarmIntents
import com.alarmatika.app.system.scheduler.AndroidAlarmScheduler
import com.alarmatika.app.system.service.AlarmRingingService
import com.alarmatika.app.ui.components.MIN_KEY_HEIGHT_DP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidAlarmSchedulerAndReceiverTest {

    @Test
    fun scheduleAndCancel_registersAndClearsAlarmClockInAlarmManager() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)

        val scheduler = AndroidAlarmScheduler(context, NextTriggerCalculator())
        val alarm = Alarm(id = 7L, hour = 6, minute = 15, isEnabled = true)

        val scheduledAt = scheduler.schedule(alarm)
        assertNotNull(scheduledAt)
        val nextAlarmClock = alarmManager.nextAlarmClock
        assertNotNull("setAlarmClock harus terdaftar di AlarmManager", nextAlarmClock)
        assertEquals(scheduledAt, nextAlarmClock.triggerTime)

        scheduler.cancel(alarm.id)
        assertNull("Alarm harus hilang setelah cancel()", alarmManager.nextAlarmClock)
    }

    @Test
    fun alarmReceiver_startsAlarmRingingServiceWithExpectedExtras() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val receiver = AlarmReceiver()
        val triggerIntent = Intent(AlarmIntents.ACTION_ALARM_TRIGGER).apply {
            putExtra(AlarmIntents.EXTRA_ALARM_ID, 12L)
            putExtra(AlarmIntents.EXTRA_TRIGGER_TYPE, AlarmIntents.TRIGGER_TYPE_SCHEDULED)
            putExtra(AlarmIntents.EXTRA_SNOOZE_COUNT_USED, 1)
        }

        receiver.onReceive(context, triggerIntent)

        val startedService = shadowOf(context as android.app.Application).nextStartedService
        assertNotNull("AlarmReceiver harus memulai AlarmRingingService", startedService)
        assertEquals(AlarmRingingService::class.java.name, startedService.component?.className)
        assertEquals(AlarmIntents.ACTION_SERVICE_START, startedService.action)
        assertEquals(12L, startedService.getLongExtra(AlarmIntents.EXTRA_ALARM_ID, -1L))
        assertEquals(1, startedService.getIntExtra(AlarmIntents.EXTRA_SNOOZE_COUNT_USED, -1))
    }

    @Test
    fun notificationHelper_setsFullScreenIntentAndOngoingCategoryAlarm() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = AlarmNotificationHelper(context)
        val notification = helper.buildRingingNotification(
            alarmId = 3L,
            alarmLabel = "Bangun Pagi",
            timeText = "05:30"
        )

        assertNotNull("Full-screen intent wajib terpasang", notification.fullScreenIntent)
        assertEquals("alarm", notification.category)
        assertTrue("Target tinggi tombol keypad minimal 64dp", MIN_KEY_HEIGHT_DP >= 64)
    }
}
