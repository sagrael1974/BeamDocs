package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.usePdfRenderer
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Draws stamps onto a readable source PDF into a new plaintext output file, and does nothing else.
 *
 * It runs inside the readable scope of the source, so nothing but the stamping sees the plaintext.
 * A signed copy and a document revision both stamp through here; what happens to the output — a new
 * row or a new revision of the same row — is the caller's.
 */
@Singleton
class SourcePdfStamper @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val stampBitmapLoader: StampBitmapLoader,
    private val overlaySigningStrategy: OverlaySigningStrategy,
    private val rasterSigningStrategy: RasterSigningStrategy,
    private val privacyLogger: PrivacyLogger
) {
    suspend fun stamp(
        original: File,
        outputName: String,
        stamps: List<PlacedStamp>,
        startMs: Long,
        inMemorySignatures: Map<String, ByteArray> = emptyMap()
    ): StampedPdf {
        if (!original.exists()) return StampedPdf.Failed(SignedPdfOutcome.UnreadablePdf)
        if (!PdfProcessingPolicy.isWithinFileSizeLimit(original.length())) {
            return StampedPdf.Failed(SignedPdfOutcome.TooLarge)
        }

        var actualPageCount = 0
        val validationFailure = ParcelFileDescriptor.open(original, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).usePdfRenderer { renderer ->
                actualPageCount = renderer.pageCount
                SignedCopyValidation.failureFor(renderer.pageCount, stamps)
            }
        }
        if (validationFailure != null) return StampedPdf.Failed(validationFailure)

        val sources = when (val resolution = stampBitmapLoader.resolve(stamps, inMemorySignatures)) {
            is StampResolution.Failed -> return StampedPdf.Failed(resolution.outcome)
            is StampResolution.Ready -> resolution.stamps
        }
        val output = documentStore.createDocumentFile(outputName)

        // Overlay preserves the text layer / size; raster is the reliable
        // fallback for anything overlay can't place (encrypted, rotated, …).
        signIntoOutputOrDelete(
            output = output,
            overlay = { overlaySigningStrategy.sign(original, output, sources) },
            raster = { rasterSigningStrategy.sign(original, output, sources) },
            onPath = { privacyLogger.debug(SafeErrorCode.of(it.marker)) }
        )

        privacyLogger.debug(
            SafeErrorCode.of("sign_save"),
            PrivacyMetadata.of(
                "duration_ms" to PrivacySafeString.count(SystemClock.elapsedRealtime() - startMs),
                "pages" to PrivacySafeString.count(actualPageCount),
                "in_kb" to PrivacySafeString.count(original.length() / 1024L),
                "out_kb" to PrivacySafeString.count(output.length() / 1024L)
            )
        )
        return StampedPdf.Stamped(outputPath = output.absolutePath, pageCount = actualPageCount)
    }
}

sealed interface StampedPdf {
    data class Stamped(val outputPath: String, val pageCount: Int) : StampedPdf {
        override fun toString(): String = "Stamped(redacted, pageCount=$pageCount)"
    }

    data class Failed(val outcome: SignedPdfOutcome) : StampedPdf
}
