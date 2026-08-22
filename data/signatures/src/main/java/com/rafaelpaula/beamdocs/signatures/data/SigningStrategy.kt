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
 * Stamps [placement].pageIndex of [source] with [signature], writing the whole document
 * to [output]. Throws on failure or when the strategy can't handle the input (e.g. the
 * overlay strategy on a rotated page) so the caller can fall back.
 */
interface SigningStrategy {
    suspend fun sign(source: File, output: File, signature: Bitmap, placement: SignaturePlacement)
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
