package com.rafaelpaula.beamdocs.documents.ui.postscan

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PostScanPreviewViewModelTest {

    @Test
    fun `delegates staged reference to the injected preview loader`() = runTest {
        val loader = RecordingPreviewLoader()
        val viewModel = PostScanPreviewViewModel(loader)

        val result = viewModel.renderFirstPage("staged-ref")

        assertEquals("staged-ref", loader.receivedRef)
        assertEquals(StagedPdfPreviewResult.Ready(bitmap = null), result)
    }
}

private class RecordingPreviewLoader : StagedPdfPreviewLoader {
    var receivedRef: String? = null

    override suspend fun renderFirstPage(stagedPdfPath: String?): StagedPdfPreviewResult {
        receivedRef = stagedPdfPath
        return StagedPdfPreviewResult.Ready(bitmap = null)
    }
}
