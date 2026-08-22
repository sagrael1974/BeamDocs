package com.rafaelpaula.beamdocs.signatures.domain.model

import java.io.Serializable

/** Ink colors offered when drawing a signature. Blue is common on DE/PL paperwork. */
enum class SignatureInkColor {
    Black,
    Blue
}

/**
 * A single sampled point of a drawn stroke. Coordinates are normalized 0..1 to the
 * drawing area (see [DrawnSignature]); [pressure] is 0..1 (finger reports ~1);
 * [timestampMs] is only needed while drawing to derive stroke-width from velocity —
 * persistence may drop it (it is behavioral biometric dynamics).
 */
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float,
    val timestampMs: Long
) : Serializable

data class SignatureStroke(
    val points: List<StrokePoint>
) : Serializable

/**
 * A hand-drawn signature stored as vectors, not pixels — so the same signature can be
 * rasterized at any resolution (240 dpi on A4) without loss. Strokes are normalized
 * 0..1 relative to the drawing area; [aspectRatio] (drawing-area width / height) lets
 * the renderer restore the true shape from the per-axis normalization. Same reasoning
 * as [SignaturePlacement], for the same reason.
 */
data class DrawnSignature(
    val strokes: List<SignatureStroke>,
    val aspectRatio: Float,
    val inkColor: SignatureInkColor
) : Serializable {
    val hasInk: Boolean get() = strokes.any { it.points.isNotEmpty() }
}
