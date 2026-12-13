package com.alarmatika.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AlarmatikaExtendedColors(
    val success: Color,
    val warning: Color
)

val LocalAlarmatikaExtendedColors = staticCompositionLocalOf {
    AlarmatikaExtendedColors(
        success = DarkSuccess,
        warning = DarkWarning
    )
}

val AlarmatikaDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    background = AmoledBlack,
    onBackground = DarkOnBackground,
    surface = AmoledBlack,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceContainer,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerLowest = AmoledBlack,
    error = DarkError,
    onError = DarkOnError,
    outline = DarkOutline
)

val AlarmatikaLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightBackground,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceContainerHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    error = LightError,
    onError = LightOnError,
    outline = LightOutline
)

object AlarmatikaThemeDefaults {
    val extendedColors: AlarmatikaExtendedColors
        @Composable get() = LocalAlarmatikaExtendedColors.current
}

@Composable
fun AlarmatikaTheme(
    darkTheme: Boolean = true,
    forceAmoledDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = forceAmoledDark || darkTheme
    val colorScheme = if (useDark) AlarmatikaDarkColorScheme else AlarmatikaLightColorScheme
    val extendedColors = if (useDark) {
        AlarmatikaExtendedColors(success = DarkSuccess, warning = DarkWarning)
    } else {
        AlarmatikaExtendedColors(success = LightSuccess, warning = LightWarning)
    }

    CompositionLocalProvider(LocalAlarmatikaExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AlarmatikaTypography,
            content = content
        )
    }
}
