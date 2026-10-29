package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the two PDF render steps the scan handoff needs before a document exists:
 * warming the platform renderer while the scanner starts, and rendering page zero of the
 * scanner's result so the review screen can show something during the transition.
 *
 * Both used to live in the navigation graph, which put `PdfRenderer`, `PdfDocument` and
 * `ParcelFileDescriptor` in the composition root. The renderer stays behind this boundary;
 * callers only ever see a [Bitmap].
 */
@Singleton
class PdfHandoffRenderCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: CoroutineDispatchers,
    private val privacyLogger: PrivacyLogger
) {
    private val prewarmed = AtomicBoolean(false)

    /**
     * Loads the platform PDF renderer once per process against a one-pixel throwaway document,
     * so the first real render does not pay class loading and native initialisation.
     *
     * Idempotent and best-effort: a failure leaves the flag unset so a later call retries, and
     * never surfaces to the caller — warming is an optimisation, not a step of the scan flow.
     */
    suspend fun prewarm() {
        if (prewarmed.get()) return
        withContext(dispatchers.io) {
            runCatchingNonSuspending {
                val warmupFile = File(context.cacheDir, WARMUP_FILE_NAME)
                writeWarmupPdf(warmupFile)
                ParcelFileDescriptor.open(warmupFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    .use { descriptor ->
                        PdfRenderer(descriptor).usePdfRenderer { renderer ->
                            if (renderer.pageCount > 0) {
                                renderer.openPage(0).usePage { page ->
                                    val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                                    page.render(
                                        bitmap,
                                        null,
                                        null,
                                        PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                                    )
                                    bitmap.recycle()
                                }
                            }
                        }
                    }
                warmupFile.delete()
                prewarmed.set(true)
            }.onFailure {
                privacyLogger.debug(SafeErrorCode.of("pdf_renderer_prewarm_failed"))
            }
        }
    }

    /**
     * Renders page zero of [uri] scaled to [targetWidthPx] for the scan/import review handoff.
     *
     * Returns null when the document has no pages or cannot be opened; the handoff then shows
     * its placeholder instead. The caller owns the returned bitmap.
     */
    suspend fun renderFirstPage(uri: OperationalUri, targetWidthPx: Int): Bitmap? =
        withContext(dispatchers.io) {
            runCatchingNonSuspending {
                context.contentResolver
                    .openFileDescriptor(uri.unwrapForOperation(), "r")
                    ?.use { descriptor ->
                        PdfRenderer(descriptor).usePdfRenderer { renderer ->
                            if (renderer.pageCount <= 0) {
                                null
                            } else {
                                renderer.openPage(0).usePage { page ->
                                    page.renderPageBitmap(targetWidthPx)
                                }
                            }
                        }
                    }
            }.onFailure {
                privacyLogger.error(SafeErrorCode.of("pdf_handoff_first_page_render_failed"))
            }.getOrNull()
        }

    private fun writeWarmupPdf(file: File) {
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(1, 1, 1).create()
            val page = document.startPage(pageInfo)
            document.finishPage(page)
            file.outputStream().use(document::writeTo)
        } finally {
            document.close()
        }
    }

    private companion object {
        const val WARMUP_FILE_NAME = "beamdocs_pdf_renderer_warmup.pdf"
    }
}
