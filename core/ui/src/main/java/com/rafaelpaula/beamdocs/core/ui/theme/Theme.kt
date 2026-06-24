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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.draw.drawBehind
import androidx.core.view.WindowCompat
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = BackgroundDark,
    primaryContainer = SelectedContainerDark,
    onPrimaryContainer = OnSelectedContainerDark,
    secondary = SuccessDark,
    onSecondary = BackgroundDark,
    tertiary = PremiumDark,
    onTertiary = BackgroundDark,
    background = Color.Transparent,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceRaisedDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineStrongDark,
    outlineVariant = BorderSoftDark,
    error = ErrorDark,
    onError = BackgroundDark,
    errorContainer = ErrorDark,
    onErrorContainer = BackgroundDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = SelectedContainerLight,
    onPrimaryContainer = OnSelectedContainerLight,
    secondary = SuccessLight,
    onSecondary = Color.White,
    tertiary = WarningLight,
    onTertiary = Color.White,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceRaisedLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineStrongLight,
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
                BeamDarkGradientBase.toArgb()
            } else {
                colorScheme.background.toArgb()
            }
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography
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

private val BeamDarkGradientBase = Color(0xFF031014)

private val BeamDarkModeGradient = Brush.verticalGradient(
    colorStops = arrayOf(
        0f to Color(0xFF051923),
        0.52f to Color(0xFF031014),
        1f to Color(0xFF041216)
    )
)

private fun Modifier.beamAppBackground(darkTheme: Boolean): Modifier {
    return if (darkTheme) {
        drawBehind {
            drawRect(BeamDarkModeGradient)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF187786).copy(alpha = 0.34f),
                        Color.Transparent
                    ),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.22f),
                    radius = size.maxDimension * 0.36f
                ),
                radius = size.maxDimension * 0.36f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.22f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF10E5C8).copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.68f),
                    radius = size.maxDimension * 0.3f
                ),
                radius = size.maxDimension * 0.3f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.68f)
            )
        }
    } else {
        drawBehind { drawRect(BackgroundLight) }
    }
}
