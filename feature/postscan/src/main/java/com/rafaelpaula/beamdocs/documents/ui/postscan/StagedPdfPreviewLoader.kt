package com.rafaelpaula.beamdocs.documents.ui.postscan

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderResult
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionManager
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionOpenResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

interface StagedPdfPreviewLoader {
    /**
     * [stagedPdfPath] is the value the data layer resolved onto the session. `null` means there is
     * no readable staged file, never a reason to fall back to the stored locator.
     */
    suspend fun renderFirstPage(stagedPdfPath: String?): StagedPdfPreviewResult
}

class PdfSessionStagedPdfPreviewLoader @Inject constructor(
    private val sessionManager: PdfViewerSessionManager
) : StagedPdfPreviewLoader {
    override suspend fun renderFirstPage(stagedPdfPath: String?): StagedPdfPreviewResult {
        if (stagedPdfPath == null) {
            return StagedPdfPreviewResult.Error(StagedPdfPreviewError.SourceUnavailable)
        }
        return when (val result = sessionManager.openSession(
            pdfPath = stagedPdfPath,
            purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW
        )) {
            is PdfViewerSessionOpenResult.Error -> StagedPdfPreviewResult.Error(result.error.toPreviewError())
            is PdfViewerSessionOpenResult.Success -> result.session.use { session ->
                when (val page = session.renderPage(FIRST_PAGE_INDEX, PREVIEW_TARGET_WIDTH_PX)) {
                    is PdfViewerPageRenderResult.Error -> StagedPdfPreviewResult.Error(StagedPdfPreviewError.RenderFailed)
                    is PdfViewerPageRenderResult.Ready -> StagedPdfPreviewResult.Ready(page.bitmap)
                }
            }
        }
    }

    private fun PdfViewerSessionError.toPreviewError(): StagedPdfPreviewError =
        when (this) {
            PdfViewerSessionError.SOURCE_UNAVAILABLE -> StagedPdfPreviewError.SourceUnavailable
            PdfViewerSessionError.OPEN_FAILED,
            PdfViewerSessionError.EMPTY_DOCUMENT -> StagedPdfPreviewError.RenderFailed
        }

    private companion object {
        const val FIRST_PAGE_INDEX = 0
        const val PREVIEW_TARGET_WIDTH_PX = POST_SCAN_PREVIEW_RENDER_WIDTH
    }
}

sealed interface StagedPdfPreviewResult {
    data class Ready(val bitmap: Bitmap?) : StagedPdfPreviewResult
    data class Error(val error: StagedPdfPreviewError) : StagedPdfPreviewResult
}

enum class StagedPdfPreviewError {
    SourceUnavailable,
    RenderFailed
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StagedPdfPreviewLoaderModule {
    @Binds
    abstract fun bindStagedPdfPreviewLoader(
        loader: PdfSessionStagedPdfPreviewLoader
    ): StagedPdfPreviewLoader
}
