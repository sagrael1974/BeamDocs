package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess
import com.rafaelpaula.beamdocs.core.file.renderPageBitmap
import com.rafaelpaula.beamdocs.core.file.usePage
import com.rafaelpaula.beamdocs.core.file.usePdfRenderer
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldKeywords
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureFieldSuggestion
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class PdfSigningRepository @Inject constructor(
    private val editingBase: DocumentEditingBaseAccess,
    private val privacyLogger: PrivacyLogger,
    private val dispatchers: CoroutineDispatchers
) : com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository {
    override suspend fun renderPage(documentId: Long, pageIndex: Int, targetWidth: Int): SignaturePagePreview? =
        withContext(dispatchers.io) {
            val startMs = SystemClock.elapsedRealtime()
            suspendRunCatching {
                // The page Fill draws on: the source in display order and rotation (page tools R3a).
                val read = editingBase.withPdf(documentId) { pdfFile ->
                    if (!PdfProcessingPolicy.isWithinFileSizeLimit(pdfFile.length())) return@withPdf null
                    val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    pfd.use {
                        PdfRenderer(it).usePdfRenderer { renderer ->
                            if (!PdfProcessingPolicy.isWithinSigningPageLimit(renderer.pageCount)) return@withPdf null
                            if (pageIndex !in 0 until renderer.pageCount) return@withPdf null
                            renderer.openPage(pageIndex).usePage { page ->
                                page.renderPageBitmap(
                                    targetWidth = targetWidth,
                                    maxPixels = PdfProcessingPolicy.MAX_SIGNING_RENDER_PIXELS
                                ).toPagePreview()
                            }
                        }
                    }
                }
                (read as? DocumentPdfReadResult.Read)?.value
            }.onFailure {
                privacyLogger.error(SafeErrorCode.of("signature_pdf_preview_failed"))
            }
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
}
