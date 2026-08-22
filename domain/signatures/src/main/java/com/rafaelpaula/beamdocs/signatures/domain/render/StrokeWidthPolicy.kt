package com.rafaelpaula.beamdocs.signatures.domain.render

/**
 * Maps drawing dynamics to a stroke-width multiplier so a drawn line reads like a pen,
 * not a marker: faster movement thins the line, more pressure thickens it. Pure and
 * deterministic — the geometry layer calls this per sampled point, then smooths the
 * result between neighbors so width never jumps between segments.
 */
object StrokeWidthPolicy {
    /** Multiplier bounds relative to the base width. Never zero — a line must stay visible. */
    const val MIN_FRACTION = 0.4f
    const val MAX_FRACTION = 1.0f

    // Velocity (normalized units per ms) at which the line reaches roughly half thinning.
    private const val VELOCITY_HALF = 0.0018f
    // How much pressure lifts the width: pressure 0 -> PRESSURE_FLOOR, pressure 1 -> 1.0.
    private const val PRESSURE_FLOOR = 0.65f

    /**
     * @param velocity normalized distance covered per millisecond (>= 0)
     * @param pressure 0..1 (finger typically reports ~1)
     * @return width multiplier in [[MIN_FRACTION], [MAX_FRACTION]]
     */
    fun widthFraction(velocity: Float, pressure: Float): Float {
        val v = velocity.coerceAtLeast(0f)
        // Monotonically decreasing in velocity, smooth, in (0,1].
        val velocityFactor = VELOCITY_HALF / (VELOCITY_HALF + v)
        val p = pressure.coerceIn(0f, 1f)
        val pressureFactor = PRESSURE_FLOOR + (1f - PRESSURE_FLOOR) * p
        return (velocityFactor * pressureFactor).coerceIn(MIN_FRACTION, MAX_FRACTION)
    }
}
