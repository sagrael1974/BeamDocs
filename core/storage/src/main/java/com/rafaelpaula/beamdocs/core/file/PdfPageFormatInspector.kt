package com.rafaelpaula.beamdocs.core.file

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import javax.inject.Inject

data class PdfPageFormatInspection(
    val pageCount: Int,
    val allPagesA4: Boolean,
    val allPagesPortraitA4: Boolean,
    val allPagesLandscapeA4Equivalent: Boolean,
    val hasMixedPageSizes: Boolean,
    val hasRotation: Boolean,
    val nonA4PageCount: Int,
    val maxDeviationPt: Int
)

class PdfPageFormatInspector @Inject constructor() {
    fun inspect(
        pdfFile: File,
        policy: PdfLayoutPolicy = PdfLayoutPolicy.A4PortraitFit
    ): PdfPageFormatInspection? {
        if (policy != PdfLayoutPolicy.A4PortraitFit) return null
        if (!pdfFile.exists() || !pdfFile.isFile || !pdfFile.canRead()) return null

        return runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    inspect(renderer)
                }
            }
        }.getOrNull()
    }

    internal fun inspect(pageSizes: List<PdfPageSize>): PdfPageFormatInspection {
        val pageCount = pageSizes.size
        val first = pageSizes.firstOrNull()
        return PdfPageFormatInspection(
            pageCount = pageCount,
            allPagesA4 = pageCount > 0 && pageSizes.all(PdfA4Policy::isA4Equivalent),
            allPagesPortraitA4 = pageCount > 0 && pageSizes.all(PdfA4Policy::isPortraitA4),
            allPagesLandscapeA4Equivalent = pageCount > 0 &&
                pageSizes.all(PdfA4Policy::isLandscapeA4Equivalent),
            hasMixedPageSizes = first != null && pageSizes.any { pageSize ->
                pageSize.widthPt != first.widthPt || pageSize.heightPt != first.heightPt
            },
            hasRotation = pageSizes.any(PdfPageSize::hasRotation),
            nonA4PageCount = pageSizes.count { !PdfA4Policy.isA4Equivalent(it) },
            maxDeviationPt = pageSizes.maxOfOrNull(PdfA4Policy::deviationFromA4) ?: 0
        )
    }

    private fun inspect(renderer: PdfRenderer): PdfPageFormatInspection {
        val pageSizes = buildList {
            for (index in 0 until renderer.pageCount) {
                val page = renderer.openPage(index)
                page.use {
                    add(PdfPageSize(widthPt = it.width, heightPt = it.height))
                }
            }
        }
        return inspect(pageSizes)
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
