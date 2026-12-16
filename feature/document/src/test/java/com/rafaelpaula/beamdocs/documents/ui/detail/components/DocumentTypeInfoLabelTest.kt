package com.rafaelpaula.beamdocs.documents.ui.detail.components

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `podglad-b-more` P4-AC3 / D10: the info sheet's type row reads the type the picker preselects, through
 * the picker's own labels. A missing or unrecognised stored value preselects nothing and reads "other".
 */
class DocumentTypeInfoLabelTest {

    @Test
    fun `a recognised stored type is preselected and labelled as the picker labels it`() {
        val type = document(analysisType = DocumentType.INVOICE.name).currentDocumentType()

        assertEquals(DocumentType.INVOICE, type)
        assertEquals(R.string.analysis_type_invoice, documentTypeLabelRes(type))
    }

    @Test
    fun `a document filed only by category reads the type of that category`() {
        val type = document(category = DocumentType.CONTRACT.categoryKey).currentDocumentType()

        assertEquals(DocumentType.CONTRACT, type)
        assertEquals(R.string.analysis_type_contract, documentTypeLabelRes(type))
    }

    @Test
    fun `a missing stored type preselects nothing and reads other`() {
        val type = document().currentDocumentType()

        assertNull(type)
        assertEquals(R.string.analysis_type_other, documentTypeLabelRes(type))
    }

    @Test
    fun `an unrecognised stored type preselects nothing and reads other`() {
        val type = document(analysisType = "NOT_A_TYPE", category = "not-a-category").currentDocumentType()

        assertNull(type)
        assertEquals(R.string.analysis_type_other, documentTypeLabelRes(type))
    }

    private fun document(analysisType: String? = null, category: String? = null) = DocumentDetailUiModel(
        id = 1L,
        fileName = "Synthetic.pdf",
        displayName = "Synthetic",
        formattedDate = "16 Dec 2026, 12:00",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        analysisType = analysisType,
        category = category
    )
}
