package com.alarmatika.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alarmatika.app.ui.editor.AlarmEditorScreen
import com.alarmatika.app.ui.editor.AlarmEditorViewModel
import com.alarmatika.app.ui.list.AlarmListScreen

object AlarmatikaRoutes {
    const val ALARM_LIST = "alarm_list"
    const val ALARM_EDITOR_PATTERN = "alarm_editor/{${AlarmEditorViewModel.ARG_ALARM_ID}}"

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
            AlarmListScreen(
                onAddAlarm = {
                    navController.navigate(AlarmatikaRoutes.alarmEditor(AlarmEditorViewModel.NEW_ALARM_ID))
                },
                onEditAlarm = { alarmId ->
                    navController.navigate(AlarmatikaRoutes.alarmEditor(alarmId))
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
    }
}
