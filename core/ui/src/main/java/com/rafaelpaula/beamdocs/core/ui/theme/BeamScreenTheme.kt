package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.luminance

/**
 * Renders [content] in the design the registry gives [screen] (`docs/design.md` -> Screen opt-in
 * (step 2)). Everything hosted inside inherits that design, until a pinned overlay wraps itself in
 * its own screen (Search).
 *
 * The mode stays the one of the surrounding scheme (the [BeamColors.current] rule: a dark `surface`
 * means dark). When the design is already the provided one, [content] runs as it is, so it reads the
 * parent's instances. Otherwise the design, the colour scheme, the typography and the shapes of that
 * design and mode are provided, and the content colour becomes that scheme's `onBackground`. Unlike `ScannerAppTheme` this writes nothing to the window (status
 * bar colour and icons, `FLAG_SECURE`) and paints no background: the screen paints its own.
 */
@Composable
fun BeamScreenTheme(screen: BeamScreen, content: @Composable () -> Unit) {
    val design = beamDesignFor(screen)
    if (design == LocalBeamDesign.current) {
        content()
    } else {
        val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val values = beamThemeValues(design, dark)
        // The content colour the host gave (the shell's `onBackground`) moves to the design's own,
        // so text and icons drawn outside the screen's Scaffold or Surface follow it too.
        CompositionLocalProvider(
            LocalBeamDesign provides design,
            LocalContentColor provides values.colorScheme.onBackground
        ) {
            MaterialTheme(
                colorScheme = values.colorScheme,
                typography = values.typography,
                shapes = values.shapes,
                content = content
            )
        }
    }
}
