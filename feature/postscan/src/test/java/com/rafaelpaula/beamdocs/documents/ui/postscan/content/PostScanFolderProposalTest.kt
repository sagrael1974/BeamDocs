package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderDecision
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The review's folder proposal carries the folder it was decided for. The staged header uses the
 * same decision as Detail, so it neither duplicates an alias folder in another language nor picks
 * one of several.
 */
class PostScanFolderProposalTest {

    private val invoices = FolderItem(id = 4L, name = "Invoices", createdAt = 0L)
    private val facturas = FolderItem(id = 5L, name = "Facturas", createdAt = 0L)
    private val insurance = FolderItem(id = 6L, name = "Ubezpieczenia", createdAt = 0L)

    @Test
    fun `a confident header proposes an alias folder in another language by id`() {
        val decision = preSaveHeaderFolderDecision("invoice", isHighConfidence = true, listOf(invoices))

        assertEquals(
            PostScanFolderProposal("Invoices", invoices.id),
            headerProposal(decision, headerNewFolderName = "Faktury")
        )
    }

    @Test
    fun `several alias folders give the header no proposal and no duplicate`() {
        listOf(listOf(invoices, facturas), listOf(facturas, invoices)).forEach { folders ->
            val decision = preSaveHeaderFolderDecision("invoice", isHighConfidence = true, folders)

            assertEquals(FolderDecision.Ambiguous, decision)
            assertEquals(null, headerProposal(decision, headerNewFolderName = null))
        }
    }

    @Test
    fun `without an alias folder the header proposes a new folder by name`() {
        val decision = preSaveHeaderFolderDecision("invoice", isHighConfidence = true, emptyList())

        assertEquals(FolderDecision.ProposedCategory("invoice"), decision)
        assertEquals(
            PostScanFolderProposal("Faktury", existingFolderId = null),
            headerProposal(decision, headerNewFolderName = "Faktury")
        )
    }

    @Test
    fun `an insurance header reaches an existing folder but never proposes a new one`() {
        assertEquals(
            FolderDecision.ExistingFolder(insurance, FolderDecision.Source.ALIAS),
            preSaveHeaderFolderDecision("insurance", isHighConfidence = true, listOf(insurance))
        )
        assertEquals(
            FolderDecision.None,
            preSaveHeaderFolderDecision("insurance", isHighConfidence = true, emptyList())
        )
    }

    @Test
    fun `a header below high confidence decides no folder`() {
        assertEquals(
            FolderDecision.None,
            preSaveHeaderFolderDecision("invoice", isHighConfidence = false, listOf(invoices))
        )
    }

    @Test
    fun `full OCR's existing folder replaces the header proposal once it arrives`() {
        val headerDecision = preSaveHeaderFolderDecision("invoice", isHighConfidence = true, listOf(invoices))
        val ocrDone = document().copy(
            ocrStatus = OcrStatus.DONE,
            preferredFolderName = "Rachunki",
            suggestedFolderId = 11L
        )

        assertEquals(
            PostScanFolderProposal("Rachunki", 11L),
            postScanFolderProposal(ocrDone, null, headerDecision, headerNewFolderName = null)
        )
    }

    @Test
    fun `full OCR's new-folder proposal replaces the header proposal`() {
        val headerDecision = preSaveHeaderFolderDecision("invoice", isHighConfidence = true, listOf(invoices))

        assertEquals(
            PostScanFolderProposal("Umowy", existingFolderId = null),
            postScanFolderProposal(
                document().copy(ocrStatus = OcrStatus.DONE),
                documentNewFolderName = "Umowy",
                headerDecision = headerDecision,
                headerNewFolderName = null
            )
        )
    }

    private fun headerProposal(decision: FolderDecision, headerNewFolderName: String?) =
        postScanFolderProposal(document(), null, decision, headerNewFolderName)

    private fun document() = DocumentDetailUiModel(
        id = 7L,
        fileName = "Scan.pdf",
        displayName = "Scan",
        formattedDate = "25 Sep 2026",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "",
        ocrStatus = OcrStatus.PENDING,
        extractedText = null
    )
}
