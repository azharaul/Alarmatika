package com.alarmatika.app.system.permissions

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class PermissionKind {
    EXACT_ALARM,
    FULL_SCREEN_INTENT,
    NOTIFICATIONS,
    BATTERY_OPTIMIZATION
}

data class PermissionStatusItem(
    val kind: PermissionKind,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val isCritical: Boolean
)

data class PermissionHealthSnapshot(
    val exactAlarmGranted: Boolean,
    val fullScreenIntentGranted: Boolean,
    val notificationsGranted: Boolean,
    val batteryOptimizationIgnored: Boolean
) {
    val items: List<PermissionStatusItem>
        get() = listOf(
            PermissionStatusItem(
                kind = PermissionKind.EXACT_ALARM,
                title = "Alarm Tepat Waktu (Exact Alarm)",
                description = "Diperlukan Android 12+ agar alarm berbunyi presisi tepat detik dan menembus Doze mode.",
                isGranted = exactAlarmGranted,
                isCritical = true
            ),
            PermissionStatusItem(
                kind = PermissionKind.FULL_SCREEN_INTENT,
                title = "Layar Penuh di Lockscreen",
                description = "Diperlukan Android 14+ agar layar tantangan matematika langsung muncul saat layar terkunci.",
                isGranted = fullScreenIntentGranted,
                isCritical = true
            ),
            PermissionStatusItem(
                kind = PermissionKind.NOTIFICATIONS,
                title = "Notifikasi Alarm",
                description = "Diperlukan Android 13+ untuk Foreground Service alarm dan pemberitahuan Missed Alarm.",
                isGranted = notificationsGranted,
                isCritical = true
            ),
            PermissionStatusItem(
                kind = PermissionKind.BATTERY_OPTIMIZATION,
                title = "Bebas Optimasi Baterai",
                description = "Mencegah sistem mematikan layanan alarm di latar belakang saat HP tidur semalaman.",
                isGranted = batteryOptimizationIgnored,
                isCritical = false
            )
        )

    val missingCriticalCount: Int
        get() = items.count { it.isCritical && !it.isGranted }

    val missingTotalCount: Int
        get() = items.count { !it.isGranted }

    val allCriticalGranted: Boolean
        get() = missingCriticalCount == 0

    val allGranted: Boolean
        get() = missingTotalCount == 0
}

data class OemBatteryGuide(
    val brand: String,
    val steps: List<String>
)

@Singleton
class PermissionInspector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun inspect(): PermissionHealthSnapshot {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val powerManager = context.getSystemService(PowerManager::class.java)

        val exactAlarmGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() ?: false
        } else {
            true
        }

        val fullScreenIntentGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificationManager?.canUseFullScreenIntent() ?: false
        } else {
            true
        }

        val runtimeNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val notificationsGranted = runtimeNotifGranted && notificationsEnabled

        val batteryIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return PermissionHealthSnapshot(
            exactAlarmGranted = exactAlarmGranted,
            fullScreenIntentGranted = fullScreenIntentGranted,
            notificationsGranted = notificationsGranted,
            batteryOptimizationIgnored = batteryIgnored
        )
    }

    fun buildSettingsIntent(kind: PermissionKind): Intent {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val intent = when (kind) {
            PermissionKind.EXACT_ALARM -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri)
                } else {
                    appDetailsIntent(pkgUri)
                }
            }
            PermissionKind.FULL_SCREEN_INTENT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkgUri)
                } else {
                    appDetailsIntent(pkgUri)
                }
            }
            PermissionKind.NOTIFICATIONS -> {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            }
            PermissionKind.BATTERY_OPTIMIZATION -> {
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri)
            }
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun buildFallbackBatterySettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun appDetailsIntent(pkgUri: Uri): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)

    companion object {
        val OEM_BATTERY_GUIDES: List<OemBatteryGuide> = listOf(
            OemBatteryGuide(
                brand = "Xiaomi / Redmi / POCO (MIUI & HyperOS)",
                steps = listOf(
                    "Buka Setelan > Aplikasi > Kelola Aplikasi > Alarmatika.",
                    "Aktifkan Mulai Otomatis (Autostart).",
                    "Buka Penghemat Baterai > pilih Tidak ada pembatasan.",
                    "Buka Perizinan Lainnya > aktifkan Tampilkan di layar kunci dan Jendela pop-up di latar belakang."
                )
            ),
            OemBatteryGuide(
                brand = "Samsung (One UI)",
                steps = listOf(
                    "Buka Pengaturan > Aplikasi > Alarmatika > Baterai.",
                    "Pilih Tidak dibatasi (Unrestricted).",
                    "Pastikan Alarmatika tidak masuk daftar Aplikasi tidur nyenyak (Deep sleeping apps) di Perawatan Perangkat."
                )
            ),
            OemBatteryGuide(
                brand = "OPPO / Realme / OnePlus (ColorOS & OxygenOS)",
                steps = listOf(
                    "Buka Pengaturan > Aplikasi > Manajemen Aplikasi > Alarmatika > Penggunaan Baterai.",
                    "Aktifkan Izinkan aktivitas latar belakang dan Izinkan peluncuran otomatis.",
                    "Kunci aplikasi di Recent Apps bila diperlukan."
                )
            ),
            OemBatteryGuide(
                brand = "Vivo / iQOO (FuntouchOS)",
                steps = listOf(
                    "Buka Pengaturan > Aplikasi > Alarmatika > Baterai > pilih Tidak dibatasi.",
                    "Buka iManager > Manajemen Aplikasi > Mulai Otomatis > aktifkan Alarmatika."
                )
            ),
            OemBatteryGuide(
                brand = "Android Murni / Pixel / Motorola",
                steps = listOf(
                    "Buka Settings > Apps > Alarmatika > App battery usage.",
                    "Pilih Unrestricted (Tidak dibatasi)."
                )
            )
        )
    }
}
