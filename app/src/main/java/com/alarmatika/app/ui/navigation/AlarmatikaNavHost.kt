package com.alarmatika.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alarmatika.app.ui.backup.BackupScreen
import com.alarmatika.app.ui.editor.AlarmEditorScreen
import com.alarmatika.app.ui.editor.AlarmEditorViewModel
import com.alarmatika.app.ui.history.HistoryScreen
import com.alarmatika.app.ui.list.AlarmListScreen
import com.alarmatika.app.ui.permissions.PermissionHealthScreen
import com.alarmatika.app.ui.permissions.PermissionWarningBanner
import com.alarmatika.app.ui.permissions.rememberPermissionHealthSnapshot

object AlarmatikaRoutes {
    const val ALARM_LIST = "alarm_list"
    const val HISTORY = "history"
    const val ALARM_EDITOR_PATTERN = "alarm_editor/{${AlarmEditorViewModel.ARG_ALARM_ID}}"
    const val PERMISSION_HEALTH = "permission_health"
    const val BACKUP = "backup"

    fun alarmEditor(alarmId: Long = AlarmEditorViewModel.NEW_ALARM_ID): String =
        "alarm_editor/$alarmId"
}

@Composable
fun AlarmatikaNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute == AlarmatikaRoutes.ALARM_LIST || currentRoute == AlarmatikaRoutes.HISTORY

    val permissionHealth = rememberPermissionHealthSnapshot()

    val permissionHealthAction: @Composable () -> Unit = {
        IconButton(onClick = { navController.navigate(AlarmatikaRoutes.BACKUP) }) {
            Icon(
                imageVector = Icons.Rounded.SaveAlt,
                contentDescription = "Backup lokal JSON",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = { navController.navigate(AlarmatikaRoutes.PERMISSION_HEALTH) }) {
            BadgedBox(
                badge = {
                    if (!permissionHealth.allGranted) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ) {
                            Text(text = permissionHealth.missingTotalCount.toString())
                        }
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.HealthAndSafety,
                    contentDescription = "Kesehatan izin alarm",
                    tint = if (permissionHealth.allGranted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline,
                        thickness = 1.dp
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.background,
                        tonalElevation = 0.dp
                    ) {
                        NavigationBarItem(
                            selected = currentRoute == AlarmatikaRoutes.ALARM_LIST,
                            onClick = {
                                navController.navigate(AlarmatikaRoutes.ALARM_LIST) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = "Alarm"
                                )
                            },
                            label = {
                                Text(
                                    text = "Alarm",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        NavigationBarItem(
                            selected = currentRoute == AlarmatikaRoutes.HISTORY,
                            onClick = {
                                navController.navigate(AlarmatikaRoutes.HISTORY) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = "Riwayat"
                                )
                            },
                            label = {
                                Text(
                                    text = "Riwayat",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val bottomInsetPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
        NavHost(
            navController = navController,
            startDestination = AlarmatikaRoutes.ALARM_LIST,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottomInsetPadding)
                .consumeWindowInsets(bottomInsetPadding)
        ) {
            composable(route = AlarmatikaRoutes.ALARM_LIST) {
                AlarmListScreen(
                    onAddAlarm = {
                        navController.navigate(AlarmatikaRoutes.alarmEditor(AlarmEditorViewModel.NEW_ALARM_ID))
                    },
                    onEditAlarm = { alarmId ->
                        navController.navigate(AlarmatikaRoutes.alarmEditor(alarmId))
                    },
                    topActions = permissionHealthAction,
                    permissionBanner = {
                        PermissionWarningBanner(
                            snapshot = permissionHealth,
                            onOpenPermissionHealth = {
                                navController.navigate(AlarmatikaRoutes.PERMISSION_HEALTH)
                            }
                        )
                    }
                )
            }

            composable(route = AlarmatikaRoutes.HISTORY) {
                HistoryScreen(
                    onGoToAlarms = {
                        navController.navigate(AlarmatikaRoutes.ALARM_LIST) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    topActions = permissionHealthAction
                )
            }

            composable(
                route = AlarmatikaRoutes.ALARM_EDITOR_PATTERN,
                arguments = listOf(
                    navArgument(AlarmEditorViewModel.ARG_ALARM_ID) {
                        type = NavType.LongType
                        defaultValue = AlarmEditorViewModel.NEW_ALARM_ID
                    }
                )
            ) {
                AlarmEditorScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(route = AlarmatikaRoutes.PERMISSION_HEALTH) {
                PermissionHealthScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(route = AlarmatikaRoutes.BACKUP) {
                BackupScreen(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
