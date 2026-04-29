package com.rafaelpaula.beamdocs.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = Indigo60,
    onPrimary = Neutral99,
    primaryContainer = Indigo30,
    onPrimaryContainer = Indigo90,
    secondary = Violet50,
    onSecondary = Neutral99,
    secondaryContainer = Violet40,
    onSecondaryContainer = Neutral95,
    background = SurfaceDark,
    onBackground = Neutral90,
    surface = SurfaceContainerDark,
    onSurface = Neutral90,
    surfaceVariant = SurfaceContainerHighDark,
    onSurfaceVariant = Neutral80,
    error = ErrorRed,
    onError = Neutral99,
    errorContainer = ErrorRedContainer,
    onErrorContainer = Neutral90,
    outline = Neutral40
)

private val LightColorScheme = lightColorScheme(
    primary = Indigo50,
    onPrimary = Neutral99,
    primaryContainer = Indigo90,
    onPrimaryContainer = Indigo10,
    secondary = Violet40,
    onSecondary = Neutral99,
    secondaryContainer = Indigo95,
    onSecondaryContainer = Indigo20,
    background = Neutral99,
    onBackground = Neutral10,
    surface = Neutral95,
    onSurface = Neutral10,
    surfaceVariant = Neutral90,
    onSurfaceVariant = Neutral40,
    error = ErrorRed,
    onError = Neutral99,
    outline = Neutral80
)

@Composable
fun ScannerAppTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
