package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspection
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentA4CopyEligibilityPolicyTest {

    @Test
    fun `allows A4 copy only for committed imported originals that are not portrait A4`() {
        val document = importedDocument()

        assertTrue(
            DocumentA4CopyEligibilityPolicy.canCreateA4Copy(
                document,
                inspection(allPagesPortraitA4 = false)
            )
        )
    }

    @Test
    fun `rejects imports already matching portrait A4 policy`() {
        assertFalse(
            DocumentA4CopyEligibilityPolicy.canCreateA4Copy(
                importedDocument(),
                inspection(allPagesPortraitA4 = true)
            )
        )
    }

    @Test
    fun `rejects scans pending drafts signed copies and failed inspections`() {
        val nonA4Inspection = inspection(allPagesPortraitA4 = false)

        assertFalse(
            DocumentA4CopyEligibilityPolicy.canCreateA4Copy(
                importedDocument(sourceType = SOURCE_TYPE_SCAN),
                nonA4Inspection
            )
        )
        assertFalse(
            DocumentA4CopyEligibilityPolicy.canCreateA4Copy(
                importedDocument(isPending = true),
                nonA4Inspection
            )
        )
        assertFalse(
            DocumentA4CopyEligibilityPolicy.canCreateA4Copy(
                importedDocument(signatureSourceDocumentId = 9L),
                nonA4Inspection
            )
        )
        assertFalse(
            DocumentA4CopyEligibilityPolicy.canCreateA4Copy(
                importedDocument(),
                inspection = null
            )
        )
    }

    private fun importedDocument(
        sourceType: String = SOURCE_TYPE_IMPORT,
        isPending: Boolean = false,
        signatureSourceDocumentId: Long? = null
    ) = DocumentItem(
        id = 7L,
        fileName = "import.pdf",
        fileUri = "secure/import.pdf",
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        sourceType = sourceType,
        isPending = isPending,
        signatureSourceDocumentId = signatureSourceDocumentId
    )

    private fun inspection(allPagesPortraitA4: Boolean) = PdfPageFormatInspection(
        pageCount = 1,
        allPagesA4 = allPagesPortraitA4,
        allPagesPortraitA4 = allPagesPortraitA4,
        allPagesLandscapeA4Equivalent = !allPagesPortraitA4,
        hasMixedPageSizes = false,
        hasRotation = false,
        nonA4PageCount = if (allPagesPortraitA4) 0 else 1,
        maxDeviationPt = if (allPagesPortraitA4) 0 else 40
    )
}
