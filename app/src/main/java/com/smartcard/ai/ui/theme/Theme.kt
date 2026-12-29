package com.smartcard.ai.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("Use device theme"), LIGHT("Light"), DARK("Dark")
}

internal val LocalThemeMode = compositionLocalOf { ThemeMode.SYSTEM }
internal val LocalSetTheme = staticCompositionLocalOf<(ThemeMode) -> Unit> { {} }

@Composable
fun SmartCardAITheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("appearance", Context.MODE_PRIVATE) }
    var mode by remember {
        mutableStateOf(ThemeMode.values().firstOrNull { it.name == preferences.getString("theme", null) }
            ?: ThemeMode.SYSTEM)
    }
    val setTheme: (ThemeMode) -> Unit = remember {
        { value ->
            mode = value
            preferences.edit().putString("theme", value.name).apply()
        }
    }
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colors = if (dark) Midnight else Lagoon
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.surface.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalThemeMode provides mode, LocalSetTheme provides setTheme) {
        MaterialTheme(colorScheme = colors, typography = Typography, content = content)
    }
}
