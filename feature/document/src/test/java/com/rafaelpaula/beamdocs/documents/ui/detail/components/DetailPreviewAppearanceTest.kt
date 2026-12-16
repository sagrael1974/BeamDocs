package com.rafaelpaula.beamdocs.documents.ui.detail.components

import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceAppearance
import org.junit.Assert.assertEquals
import org.junit.Test

/** podglad-b P5, P5-AC1: reading Detail and its Original lie on the B board; the editor keeps Standard. */
class DetailPreviewAppearanceTest {

    @Test
    fun readingDetailAndTheOriginalUseTheDetailBoard() {
        assertEquals(PdfWorkspaceAppearance.DetailBoard, detailPreviewAppearance(editing = false))
    }

    @Test
    fun theFillAndSignEditorKeepsTheStandardTray() {
        assertEquals(PdfWorkspaceAppearance.Standard, detailPreviewAppearance(editing = true))
    }
}
