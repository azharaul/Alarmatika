package com.alarmatika.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alarmatika.app.ui.editor.AlarmEditorScreen
import com.alarmatika.app.ui.editor.AlarmEditorViewModel
import com.alarmatika.app.ui.list.AlarmListScreen
import com.alarmatika.app.ui.permissions.PermissionHealthScreen
import com.alarmatika.app.ui.permissions.PermissionWarningBanner
import com.alarmatika.app.ui.permissions.rememberPermissionHealthSnapshot

object AlarmatikaRoutes {
    const val ALARM_LIST = "alarm_list"
    const val ALARM_EDITOR_PATTERN = "alarm_editor/{${AlarmEditorViewModel.ARG_ALARM_ID}}"
    const val PERMISSION_HEALTH = "permission_health"

    fun alarmEditor(alarmId: Long = AlarmEditorViewModel.NEW_ALARM_ID): String =
        "alarm_editor/$alarmId"
}

@Composable
fun AlarmatikaNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = AlarmatikaRoutes.ALARM_LIST
    ) {
        composable(route = AlarmatikaRoutes.ALARM_LIST) {
            val permissionHealth = rememberPermissionHealthSnapshot()
            AlarmListScreen(
                onAddAlarm = {
                    navController.navigate(AlarmatikaRoutes.alarmEditor(AlarmEditorViewModel.NEW_ALARM_ID))
                },
                onEditAlarm = { alarmId ->
                    navController.navigate(AlarmatikaRoutes.alarmEditor(alarmId))
                },
                topActions = {
                    IconButton(onClick = { navController.navigate(AlarmatikaRoutes.PERMISSION_HEALTH) }) {
                        BadgedBox(
                            badge = {
                                if (!permissionHealth.allGranted) {
                                    Badge(containerColor = MaterialTheme.colorScheme.error)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HealthAndSafety,
                                contentDescription = "Kesehatan Izin Alarm",
                                tint = if (permissionHealth.allGranted) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                },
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
    }
}
