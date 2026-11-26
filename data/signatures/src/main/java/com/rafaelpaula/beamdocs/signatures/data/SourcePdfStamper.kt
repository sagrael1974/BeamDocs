package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.usePdfRenderer
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import java.io.File
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Draws stamps onto a readable source PDF, after its page layout when the revision has one, into a
 * new plaintext output file, and does nothing else.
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
    private val pageLayoutPdfWriter: PageLayoutPdfWriter,
    private val privacyLogger: PrivacyLogger
) {
    /**
     * A [layout] other than the source layout is applied first and [stamps] then land on its output
     * (display) pages; such a save is lossless or refused, never rastered. The source layout
     * stamps the source as it is, overlay first and raster as the fallback.
     */
    suspend fun stamp(
        original: File,
        outputName: String,
        layout: PageLayout,
        stamps: List<PlacedStamp>,
        startMs: Long,
        inMemorySignatures: Map<String, ByteArray> = emptyMap()
    ): StampedPdf {
        if (!original.exists()) return StampedPdf.Failed(SignedPdfOutcome.UnreadablePdf)
        val applied = layout.takeUnless { it.isSource }

        var actualPageCount = 0
        val validationFailure = SignedCopyValidation.failureFor(original.length(), applied, stamps) {
            ParcelFileDescriptor.open(original, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).usePdfRenderer { renderer -> renderer.pageCount }
            }.also { actualPageCount = it }
        }
        if (validationFailure != null) return StampedPdf.Failed(validationFailure)

        val sources = when (val resolution = stampBitmapLoader.resolve(stamps, inMemorySignatures)) {
            is StampResolution.Failed -> return StampedPdf.Failed(resolution.outcome)
            is StampResolution.Ready -> resolution.stamps
        }
        val output = documentStore.createDocumentFile(outputName)

        if (applied != null) {
            writeLayoutOrDelete(original, output, applied, sources)?.let { return StampedPdf.Failed(it) }
        } else {
            // Overlay preserves the text layer / size; raster is the reliable
            // fallback for anything overlay can't place (encrypted, rotated, …).
            signIntoOutputOrDelete(
                output = output,
                overlay = { overlaySigningStrategy.sign(original, output, sources) },
                raster = { rasterSigningStrategy.sign(original, output, sources) },
                onPath = { privacyLogger.debug(SafeErrorCode.of(it.marker)) }
            )
        }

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

    /**
     * A layout that cannot be applied losslessly leaves no partial output, cancellation included.
     * A document too big for the heap (up to [com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy.MAX_PDF_PAGES]
     * pages without stamps) is a failed save, not a crash; any other refusal is thrown on.
     */
    private suspend fun writeLayoutOrDelete(
        original: File,
        output: File,
        layout: PageLayout,
        sources: List<StampSource>
    ): SignedPdfOutcome? {
        try {
            pageLayoutPdfWriter.write(original, output, layout, sources)
        } catch (cancellation: CancellationException) {
            output.delete()
            throw cancellation
        } catch (_: OutOfMemoryError) {
            output.delete()
            privacyLogger.error(SafeErrorCode.of("page_layout_out_of_memory"))
            return SignedPdfOutcome.SaveFailed
        } catch (error: Throwable) {
            output.delete()
            privacyLogger.error(SafeErrorCode.of("page_layout_write_refused"))
            throw error
        }
        privacyLogger.debug(SafeErrorCode.of("page_layout_written"))
        return null
    }
}

sealed interface StampedPdf {
    data class Stamped(val outputPath: String, val pageCount: Int) : StampedPdf {
        override fun toString(): String = "Stamped(redacted, pageCount=$pageCount)"
    }

    data class Failed(val outcome: SignedPdfOutcome) : StampedPdf
}
