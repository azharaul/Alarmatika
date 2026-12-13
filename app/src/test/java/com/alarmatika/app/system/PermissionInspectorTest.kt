package com.alarmatika.app.system

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.alarmatika.app.system.permissions.PermissionInspector
import com.alarmatika.app.system.permissions.PermissionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PermissionInspectorTest {

    @Test
    fun inspect_reportsAllFourChecksAndDetectsRevokedExactAlarm() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val inspector = PermissionInspector(context)

        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val snapshotRevoked = inspector.inspect()
        assertEquals(4, snapshotRevoked.items.size)
        assertFalse(snapshotRevoked.exactAlarmGranted)
        assertFalse(snapshotRevoked.allCriticalGranted)
        assertTrue(snapshotRevoked.missingCriticalCount >= 1)

        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val snapshotExactGranted = inspector.inspect()
        assertTrue(snapshotExactGranted.exactAlarmGranted)
    }

    @Test
    fun buildSettingsIntent_mapsEveryPermissionKindToRelevantSystemAction() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val inspector = PermissionInspector(context)

        assertEquals(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            inspector.buildSettingsIntent(PermissionKind.EXACT_ALARM).action
        )
        assertEquals(
            Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
            inspector.buildSettingsIntent(PermissionKind.FULL_SCREEN_INTENT).action
        )
        assertEquals(
            Settings.ACTION_APP_NOTIFICATION_SETTINGS,
            inspector.buildSettingsIntent(PermissionKind.NOTIFICATIONS).action
        )
        assertEquals(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            inspector.buildSettingsIntent(PermissionKind.BATTERY_OPTIMIZATION).action
        )
        assertTrue(
            "Harus menyediakan panduan bypass optimasi baterai minimal 4 OEM",
            PermissionInspector.OEM_BATTERY_GUIDES.size >= 4
        )
    }
}
