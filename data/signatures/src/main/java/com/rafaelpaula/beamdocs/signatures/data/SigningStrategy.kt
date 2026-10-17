package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import kotlinx.coroutines.CancellationException
import java.io.File

/** Which signing path actually produced the output — logged as a bare code, no file data. */
internal enum class SigningStrategyPath(val marker: String) {
    Overlay("signing_strategy_overlay"),
    RasterFallback("signing_strategy_raster_fallback")
}

/**
 * One stamp ready to draw: where it goes and how to get its pixels. [decode] returns a fresh bitmap
 * each call, so a strategy decodes a stamp only when it draws it and recycles it straight after;
 * no strategy holds every stamp's pixels at once.
 */
class StampSource(
    val placement: SignaturePlacement,
    val decode: () -> Bitmap
)

/** Decodes this stamp, hands the bitmap to [block] and recycles it on every exit. */
internal inline fun <T> StampSource.withBitmap(block: (Bitmap) -> T): T {
    val bitmap = decode()
    try {
        return block(bitmap)
    } finally {
        bitmap.recycle()
    }
}

/**
 * Writes the whole of [source] to [output] with every stamp drawn on its page, in list order, so a
 * later stamp covers an earlier one. Throws on failure or when the strategy can't handle the input
 * (e.g. the overlay strategy on an encrypted document) so the caller can fall back.
 */
interface SigningStrategy {
    suspend fun sign(source: File, output: File, stamps: List<StampSource>)
}

/**
 * Runs [overlay]; on any failure (but not cancellation) runs [raster] and reports the
 * fallback. Both write the same [output] file, so a partially-written overlay result is
 * simply overwritten by the raster pass. Pure control flow — unit-tested without Android.
 */
internal suspend fun signWithFallback(
    overlay: suspend () -> Unit,
    raster: suspend () -> Unit,
    onPath: (SigningStrategyPath) -> Unit
) {
    try {
        overlay()
        onPath(SigningStrategyPath.Overlay)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Throwable) {
        raster()
        onPath(SigningStrategyPath.RasterFallback)
    }
}

/**
 * [signWithFallback] into [output], deleting [output] when neither strategy finished, cancellation
 * included, so a failed stamp never leaves a partial signed copy behind for the registrar to find.
 */
internal suspend fun signIntoOutputOrDelete(
    output: File,
    overlay: suspend () -> Unit,
    raster: suspend () -> Unit,
    onPath: (SigningStrategyPath) -> Unit
) {
    try {
        signWithFallback(overlay, raster, onPath)
    } catch (error: Throwable) {
        output.delete()
        throw error
    }
}
