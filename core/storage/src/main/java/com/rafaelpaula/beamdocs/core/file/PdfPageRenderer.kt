package com.rafaelpaula.beamdocs.core.file

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object PdfPageRenderer {
    private val privacyLogger = PrivacyLogger()

    suspend fun renderFirstPage(
        pdfPath: String,
        targetWidth: Int = 1200,
        documentStore: SecureDocumentStore? = null
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatchingNonSuspending {
                val render: (File) -> Bitmap? = { pdfFile ->
                    val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    pfd.use {
                        PdfRenderer(it).usePdfRenderer { renderer ->
                            if (renderer.pageCount == 0) null else renderer.openPage(0).usePage { page ->
                                page.renderPageBitmap(targetWidth)
                            }
                        }
                    }
                }
                if (documentStore != null) {
                    documentStore.withReadablePdf(pdfPath, ReadablePdfPurpose.VIEWER_SESSION, render)
                } else {
                    render(File(pdfPath))
                }
            }.onFailure {
                privacyLogger.error(SafeErrorCode.of("pdf_first_page_render_failed"))
            }.getOrNull()
        }

}
