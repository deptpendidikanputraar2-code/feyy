package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalPumpaktabColors = staticCompositionLocalOf {
    AppThemePreset.MIDNIGHT_NEON.toSemanticColors()
}

val LocalThemePreset = staticCompositionLocalOf {
    AppThemePreset.MIDNIGHT_NEON
}

@Composable
fun PumpaktabTheme(
    preset: AppThemePreset = AppThemePreset.MIDNIGHT_NEON,
    content: @Composable () -> Unit
) {
    val colorScheme = preset.toColorScheme()
    val semanticColors = preset.toSemanticColors()
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !preset.isDark
                    isAppearanceLightNavigationBars = !preset.isDark
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalPumpaktabColors provides semanticColors,
        LocalThemePreset provides preset
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
