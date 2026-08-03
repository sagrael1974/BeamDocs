package com.rafaelpaula.beamdocs.signatures.domain.render

/** One smoothed sample along a stroke, in target-bitmap pixels. */
data class RenderDot(val x: Float, val y: Float, val width: Float)

data class RenderStroke(val dots: List<RenderDot>)

/**
 * A resolution-independent [DrawnSignature] flattened into concrete target-pixel
 * geometry: Bézier-smoothed sample points with per-point stroke width, plus the exact
 * canvas size to allocate. Pure data — the platform renderer only has to stroke
 * round-capped segments between consecutive dots. Everything shape-related is decided
 * here so it can be tested without Android.
 */
data class DrawnSignatureRenderPlan(
    val widthPx: Int,
    val heightPx: Int,
    val strokes: List<RenderStroke>
)
