package com.rafaelpaula.beamdocs.documents.ui.postscan

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Owns the injected staged-PDF preview boundary for the review route. */
@HiltViewModel
class PostScanPreviewViewModel @Inject constructor(
    private val stagedPdfPreviewLoader: StagedPdfPreviewLoader
) : ViewModel() {
    suspend fun renderFirstPage(stagedPdfPath: String?): StagedPdfPreviewResult =
        stagedPdfPreviewLoader.renderFirstPage(stagedPdfPath)
}
