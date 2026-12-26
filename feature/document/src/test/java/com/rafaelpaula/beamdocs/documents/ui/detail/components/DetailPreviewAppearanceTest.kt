package com.rafaelpaula.beamdocs.documents.ui.detail.components

import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceAppearance
import org.junit.Assert.assertEquals
import org.junit.Test

/** One frame for Detail's page: reading, its Original, the opening placeholder and the editor (wypelnij-b A). */
class DetailPreviewAppearanceTest {

    @Test
    fun readingDetailAndTheFillAndSignEditorUseTheSameDetailBoard() {
        assertEquals(PdfWorkspaceAppearance.DetailBoard, detailPreviewAppearance())
    }
}
