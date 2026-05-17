package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * BeamMotion — centralny system tokenów animacji BeamDocs.
 *
 * Zasady:
 * - fast   (150ms) → mikro-interakcje, ikony, checkbox
 * - standard(250ms) → karty, rozwijanie chipów, przyciski
 * - slow   (380ms) → full-screen sheets, page transitions
 * - spring → FAB, bouncey elements (feel alive)
 */
object BeamMotion {

    // ─── Duration ───────────────────────────────────────────────────────────
    const val durationFast = 150
    const val durationStandard = 250
    const val durationMedium = 300
    const val durationSlow = 380

    // ─── Easing ─────────────────────────────────────────────────────────────
    val easingStandard: Easing = FastOutSlowInEasing
    val easingEmphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)   // M3 emphasized
    val easingDecelerate: Easing = LinearOutSlowInEasing                   // enter → content slides in
    val easingAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f)   // exit → quick leave

    // ─── Tween presets ─────────────────────────────────────────────────────
    fun <T> fast(): TweenSpec<T> = tween(durationMillis = durationFast, easing = easingStandard)
    fun <T> standard(): TweenSpec<T> = tween(durationMillis = durationStandard, easing = easingStandard)
    fun <T> emphasized(): TweenSpec<T> = tween(durationMillis = durationMedium, easing = easingEmphasized)
    fun <T> slow(): TweenSpec<T> = tween(durationMillis = durationSlow, easing = easingDecelerate)

    // ─── Spring presets ─────────────────────────────────────────────────────
    /** FAB expand/collapse, badge pop — snappy but not crazy */
    fun <T> springSnappy(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )

    /** Subtle spring for cards and list items */
    fun <T> springSubtle(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    /** No bounce — for dialogs and overlays */
    fun <T> springCritical(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
}
