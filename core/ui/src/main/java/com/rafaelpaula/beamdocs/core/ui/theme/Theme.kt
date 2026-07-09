package com.rafaelpaula.beamdocs.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.draw.drawBehind
import androidx.core.view.WindowCompat
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = SelectedContainerDark,
    onPrimaryContainer = OnSelectedContainerDark,
    secondary = PrimaryDark,
    onSecondary = OnPrimaryDark,
    tertiary = PrimaryDark,
    onTertiary = OnPrimaryDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceRaisedDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceTint = Color.Transparent,
    outline = BorderSoftDark,
    outlineVariant = BorderSoftDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = SelectedContainerLight,
    onPrimaryContainer = OnSelectedContainerLight,
    secondary = PrimaryLight,
    onSecondary = OnPrimaryLight,
    tertiary = PrimaryLight,
    onTertiary = OnPrimaryLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceRaisedLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceTint = Color.Transparent,
    outline = BorderSoftLight,
    outlineVariant = OutlineLight,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorLight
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
            window.statusBarColor = if (darkTheme) {
                BeamDarkBackground.toArgb()
            } else {
                BeamLightBackground.toArgb()
            }
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = BeamShapes
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .beamAppBackground(darkTheme)
        ) {
            content()
        }
    }
}

private val BeamDarkBackground = BackgroundDark
private val BeamLightBackground = BackgroundLight

private fun Modifier.beamAppBackground(darkTheme: Boolean): Modifier {
    return if (darkTheme) {
        drawBehind {
            drawRect(BeamDarkBackground)
        }
    } else {
        drawBehind {
            drawRect(BeamLightBackground)
        }
    }
}
