package com.alarmatika.app.ui.theme

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FoundationThemeAndManifestTest {

    @Test
    fun darkColorScheme_usesTrueAmoledBlackAndWarmAmberPrimary() {
        assertEquals(Color(0xFF000000), AlarmatikaDarkColorScheme.background)
        assertEquals(Color(0xFF000000), AlarmatikaDarkColorScheme.surface)
        assertEquals(Color(0xFFFFB74D), AlarmatikaDarkColorScheme.primary)
        assertEquals(Color(0xFF151310), AlarmatikaDarkColorScheme.surfaceContainer)
    }

    @Test
    fun numericTextStyles_enableTabularNumeralsFeature() {
        assertEquals("tnum", AlarmatikaTextStyles.clockCard.fontFeatureSettings)
        assertEquals("tnum", AlarmatikaTextStyles.mathExpression.fontFeatureSettings)
        assertEquals("tnum", AlarmatikaTextStyles.answerDisplay.fontFeatureSettings)
        assertEquals("tnum", AlarmatikaTextStyles.keypadDigit.fontFeatureSettings)
        assertEquals("tnum", AlarmatikaTextStyles.statMetric.fontFeatureSettings)
        assertEquals("tnum", AlarmatikaTextStyles.historyTime.fontFeatureSettings)
        assertEquals("tnum", AlarmatikaTypography.displayLarge.fontFeatureSettings)
        assertEquals("tnum", AlarmatikaTypography.displayMedium.fontFeatureSettings)
        assertEquals("tnum", AlarmatikaTypography.displaySmall.fontFeatureSettings)
    }

    @Test
    fun manifest_declaresZeroNetworkPermissionsAndRequiredOfflineAlarmPermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = packageInfo.requestedPermissions?.toSet().orEmpty()

        assertFalse(
            "AndroidManifest.xml tidak boleh mendeklarasikan izin INTERNET",
            permissions.contains("android.permission.INTERNET")
        )
        assertFalse(
            "AndroidManifest.xml tidak boleh mendeklarasikan izin ACCESS_NETWORK_STATE",
            permissions.contains("android.permission.ACCESS_NETWORK_STATE")
        )
        assertTrue(permissions.contains("android.permission.SCHEDULE_EXACT_ALARM"))
        assertTrue(permissions.contains("android.permission.USE_FULL_SCREEN_INTENT"))
        assertTrue(permissions.contains("android.permission.RECEIVE_BOOT_COMPLETED"))
        assertTrue(permissions.contains("android.permission.FOREGROUND_SERVICE"))
    }
}
