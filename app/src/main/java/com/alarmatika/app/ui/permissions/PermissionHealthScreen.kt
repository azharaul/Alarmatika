package com.alarmatika.app.ui.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.alarmatika.app.system.permissions.OemBatteryGuide
import com.alarmatika.app.system.permissions.PermissionHealthSnapshot
import com.alarmatika.app.system.permissions.PermissionInspector
import com.alarmatika.app.system.permissions.PermissionKind
import com.alarmatika.app.system.permissions.PermissionStatusItem
import com.alarmatika.app.ui.theme.AlarmatikaThemeDefaults

@Composable
fun rememberPermissionHealthSnapshot(): PermissionHealthSnapshot {
    val context = LocalContext.current
    val inspector = remember(context) { PermissionInspector(context.applicationContext) }
    var snapshot by remember(inspector) { mutableStateOf(inspector.inspect()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, inspector) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = inspector.inspect()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return snapshot
}

@Composable
fun PermissionWarningBanner(
    snapshot: PermissionHealthSnapshot,
    onOpenPermissionHealth: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (snapshot.allGranted) return
    val extendedColors = AlarmatikaThemeDefaults.extendedColors
    val isCriticalMissing = !snapshot.allCriticalGranted

    Surface(
        onClick = onOpenPermissionHealth,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isCriticalMissing) {
            MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
        } else {
            extendedColors.warning.copy(alpha = 0.14f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isCriticalMissing) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            } else {
                extendedColors.warning.copy(alpha = 0.55f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (isCriticalMissing) MaterialTheme.colorScheme.error else extendedColors.warning,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isCriticalMissing) {
                        "${snapshot.missingCriticalCount} izin kritis alarm belum aktif"
                    } else {
                        "Optimasi baterai masih aktif"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Ketuk untuk membuka Pemeriksaan Izin agar alarm berbunyi andal saat layar terkunci.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionHealthScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val inspector = remember(context) { PermissionInspector(context.applicationContext) }
    var snapshot by remember(inspector) { mutableStateOf(inspector.inspect()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val extendedColors = AlarmatikaThemeDefaults.extendedColors

    DisposableEffect(lifecycleOwner, inspector) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = inspector.inspect()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        snapshot = inspector.inspect()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Kesehatan Izin Alarm",
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Ringkasan status keseluruhan
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (snapshot.allGranted) {
                        extendedColors.success.copy(alpha = 0.5f)
                    } else {
                        extendedColors.warning.copy(alpha = 0.5f)
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (snapshot.allGranted) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = if (snapshot.allGranted) extendedColors.success else extendedColors.warning,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (snapshot.allGranted) {
                                "Semua Izin Siap"
                            } else {
                                "${snapshot.missingTotalCount} Pengaturan Perlu Diperiksa"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Status diperbarui otomatis setiap kamu kembali dari halaman Pengaturan sistem.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Daftar 4 pemeriksaan izin Android 8-15
            snapshot.items.forEach { item ->
                PermissionStatusCard(
                    item = item,
                    onActionClick = {
                        when (item.kind) {
                            PermissionKind.NOTIFICATIONS -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    runCatching { context.startActivity(inspector.buildSettingsIntent(item.kind)) }
                                }
                            }
                            PermissionKind.BATTERY_OPTIMIZATION -> {
                                runCatching { context.startActivity(inspector.buildSettingsIntent(item.kind)) }
                                    .onFailure {
                                        runCatching {
                                            context.startActivity(inspector.buildFallbackBatterySettingsIntent())
                                        }
                                    }
                            }
                            else -> {
                                runCatching { context.startActivity(inspector.buildSettingsIntent(item.kind)) }
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Panduan Bypass Optimasi Baterai (OEM)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Beberapa produsen Android membatasi alarm latar belakang secara agresif. Ikuti panduan sesuai merek perangkatmu:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            PermissionInspector.OEM_BATTERY_GUIDES.forEach { guide ->
                OemGuideAccordionCard(guide = guide)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PermissionStatusCard(
    item: PermissionStatusItem,
    onActionClick: () -> Unit
) {
    val extendedColors = AlarmatikaThemeDefaults.extendedColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (item.isGranted) {
                        extendedColors.success.copy(alpha = 0.16f)
                    } else {
                        extendedColors.warning.copy(alpha = 0.16f)
                    }
                ) {
                    Text(
                        text = if (item.isGranted) "Aktif" else "Belum Aktif",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.isGranted) extendedColors.success else extendedColors.warning,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!item.isGranted) {
                FilledTonalButton(
                    onClick = onActionClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Buka Pengaturan Sistem")
                }
            }
        }
    }
}

@Composable
private fun OemGuideAccordionCard(guide: OemBatteryGuide) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = guide.brand,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Tutup panduan" else "Buka panduan",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (expanded) {
                guide.steps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
