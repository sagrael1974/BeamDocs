package com.rafaelpaula.beamdocs.signatures.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.data.signatures.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldKeywords
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class PdfSigningRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentStore: SecureDocumentStore,
    private val signatureRepository: SavedSignatureRepository,
    private val overlaySigningStrategy: OverlaySigningStrategy,
    private val rasterSigningStrategy: RasterSigningStrategy,
    private val privacyLogger: PrivacyLogger
) : com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository {
    override suspend fun renderPage(pdfPath: String, pageIndex: Int, targetWidth: Int): SignaturePagePreview? =
        withContext(Dispatchers.IO) {
            val startMs = SystemClock.elapsedRealtime()
            runCatching {
                documentStore.withReadablePdf(pdfPath, ReadablePdfPurpose.SIGNING) { pdfFile ->
                    if (!PdfProcessingPolicy.isWithinFileSizeLimit(pdfFile.length())) return@withReadablePdf null
                    val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    pfd.use {
                        PdfRenderer(it).use { renderer ->
                            if (!PdfProcessingPolicy.isWithinSigningPageLimit(renderer.pageCount)) return@withReadablePdf null
                            if (pageIndex !in 0 until renderer.pageCount) return@withReadablePdf null
                            renderer.openPage(pageIndex).use { page ->
                                renderPage(page, targetWidth).toPagePreview()
                            }
                        }
                    }
                }
            }.onFailure { privacyLogger.error(SafeErrorCode.of("signature_pdf_preview_failed")) }
                .getOrNull()
                .also { logDurationMs("sign_render", startMs) }
        }

    override suspend fun findSignatureField(pagePreview: SignaturePagePreview): SignatureFieldSuggestion? {
        val startMs = SystemClock.elapsedRealtime()
        return try {
            findSignatureFieldInternal(pagePreview)
        } finally {
            logDurationMs("sign_ocr", startMs)
        }
    }

    private suspend fun findSignatureFieldInternal(pagePreview: SignaturePagePreview): SignatureFieldSuggestion? {
        val pageBitmap = pagePreview.decodeBitmap() ?: return null
        return try {
            val input = InputImage.fromBitmap(pageBitmap, 0)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val text = suspendCancellableCoroutine<Text?> { continuation ->
                recognizer.process(input)
                    .addOnSuccessListener { continuation.resume(it) }
                    .addOnFailureListener {
                        privacyLogger.warn(SafeErrorCode.of("signature_field_ocr_failed"))
                        continuation.resume(null)
                    }
            } ?: return null

            val pageWidth = pageBitmap.width.toFloat()
            val pageHeight = pageBitmap.height.toFloat()

            val candidate = text.textBlocks
                .flatMap { it.lines }
                .firstOrNull { line -> SignatureFieldKeywords.matches(line.text) }
                ?: return null

            val box = candidate.boundingBox ?: return null
            val targetWidth = (pageWidth * 0.34f).coerceAtMost(pageWidth - 48f)
            val x = if (box.centerX() < pageWidth * 0.55f) {
                (box.right + 24f).coerceAtMost(pageWidth - targetWidth - 24f)
            } else {
                (box.left - targetWidth - 24f).coerceAtLeast(24f)
            }
            val y = (box.top - pageHeight * 0.035f).coerceIn(24f, pageHeight - 120f)

            SignatureFieldSuggestion(
                xPercent = x / pageWidth,
                yPercent = y / pageHeight,
                widthPercent = targetWidth / pageWidth
            )
        } finally {
            pageBitmap.recycle()
        }
    }

    override suspend fun createSignedCopy(
        document: DocumentItem,
        signaturePath: String,
        placement: SignaturePlacement
    ): SignedPdfOutcome = withContext(Dispatchers.IO) {
        val startMs = SystemClock.elapsedRealtime()
        runCatching {
            documentStore.withReadablePdfSuspending(document.fileUri, ReadablePdfPurpose.SIGNING) { original ->
                if (!original.exists()) return@withReadablePdfSuspending SignedPdfOutcome.UnreadablePdf
                if (!PdfProcessingPolicy.isWithinFileSizeLimit(original.length())) {
                    return@withReadablePdfSuspending SignedPdfOutcome.TooLarge
                }

                var actualPageCount = document.pageCount
                val validationFailure = ParcelFileDescriptor.open(original, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        actualPageCount = renderer.pageCount
                        when {
                            renderer.pageCount <= 0 -> SignedPdfOutcome.UnreadablePdf
                            !PdfProcessingPolicy.isWithinSigningPageLimit(renderer.pageCount) -> SignedPdfOutcome.TooManyPages
                            placement.pageIndex !in 0 until renderer.pageCount -> SignedPdfOutcome.InvalidPlacement
                            else -> null
                        }
                    }
                }
                if (validationFailure != null) return@withReadablePdfSuspending validationFailure

                // The signature is encrypted at rest — decrypt to bytes in memory, never a
                // plaintext file, and decode. `signaturePath` is an opaque signature ref.
                val signatureBytes = signatureRepository.loadSignatureBytes(signaturePath)
                    ?: return@withReadablePdfSuspending SignedPdfOutcome.SignatureMissing
                val signature = BitmapFactory.decodeByteArray(signatureBytes, 0, signatureBytes.size)
                    ?: return@withReadablePdfSuspending SignedPdfOutcome.SignatureMissing
                // Localized so a German UI does not hand back "… - signed". The
                // resource is file-name-safe by contract; the store sanitizes and
                // de-duplicates the result anyway. Signed status itself is carried
                // by signatureSourceDocumentId, never by this name.
                val signedBaseName = context.getString(
                    R.string.signed_copy_file_name,
                    document.fileName.removeSuffix(PdfExtension)
                )
                val output = documentStore.createDocumentFile("$signedBaseName$PdfExtension")

                try {
                    // Overlay preserves the text layer / size; raster is the reliable
                    // fallback for anything overlay can't place (encrypted, rotated, …).
                    signWithFallback(
                        overlay = { overlaySigningStrategy.sign(original, output, signature, placement) },
                        raster = { rasterSigningStrategy.sign(original, output, signature, placement) },
                        onPath = { privacyLogger.debug(SafeErrorCode.of(it.marker)) }
                    )
                } catch (error: Throwable) {
                    output.delete()
                    throw error
                } finally {
                    signature.recycle()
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
                SignedPdfOutcome.Success(
                    SignedPdfResult(
                        fileName = output.name,
                        filePath = output.absolutePath,
                        pageCount = actualPageCount
                    )
                )
            } ?: SignedPdfOutcome.UnreadablePdf
        }.onFailure { privacyLogger.error(SafeErrorCode.of("signed_pdf_creation_failed")) }
            .getOrElse { SignedPdfOutcome.UnreadablePdf }
    }

    private fun renderPage(page: PdfRenderer.Page, targetWidth: Int): Bitmap {
        val size = PdfProcessingPolicy.calculateBoundedBitmapSize(
            pageWidth = page.width,
            pageHeight = page.height,
            targetWidth = targetWidth.coerceAtLeast(1),
            maxPixels = PdfProcessingPolicy.MAX_SIGNING_RENDER_PIXELS
        )
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    private fun Bitmap.toPagePreview(): SignaturePagePreview? {
        return try {
            val bytes = ByteArrayOutputStream().use { output ->
                if (!compress(Bitmap.CompressFormat.PNG, 100, output)) return null
                output.toByteArray()
            }
            SignaturePagePreview(bytes)
        } finally {
            recycle()
        }
    }

    private fun SignaturePagePreview.decodeBitmap(): Bitmap? =
        BitmapFactory.decodeByteArray(pngBytes, 0, sizeBytes)

    private fun logDurationMs(code: String, startMs: Long) {
        privacyLogger.debug(
            SafeErrorCode.of(code),
            PrivacyMetadata.of(
                "duration_ms" to PrivacySafeString.count(SystemClock.elapsedRealtime() - startMs)
            )
        )
    }

    private companion object {
        private const val PdfExtension = ".pdf"
    }

    private inline fun <T> PdfRenderer.use(block: (PdfRenderer) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }

    private inline fun <T> PdfRenderer.Page.use(block: (PdfRenderer.Page) -> T): T {
        return try {
            block(this)
        } finally {
            close()
        }
    }
}
