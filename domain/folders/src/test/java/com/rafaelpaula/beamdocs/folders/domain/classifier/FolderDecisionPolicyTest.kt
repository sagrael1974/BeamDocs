package com.rafaelpaula.beamdocs.folders.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderDecisionPolicyTest {

    @Test
    fun `policy with an existing insurance folder suggests that folder`() {
        val insurance = folder(2L, "Ubezpieczenia")

        assertEquals(
            FolderDecision.ExistingFolder(insurance, FolderDecision.Source.ALIAS),
            decide(DocumentCategoryKeys.INSURANCE, listOf(folder(1L, "Dom"), insurance))
        )
    }

    @Test
    fun `policy without an insurance folder proposes no new folder`() {
        assertEquals(FolderDecision.None, decide(DocumentCategoryKeys.INSURANCE, listOf(folder(1L, "Dom"))))
    }

    @Test
    fun `invoice without an alias folder proposes the category at high confidence only`() {
        assertEquals(
            FolderDecision.ProposedCategory(DocumentCategoryKeys.INVOICE),
            decide(DocumentCategoryKeys.INVOICE, emptyList())
        )
        assertEquals(
            FolderDecision.None,
            decide(DocumentCategoryKeys.INVOICE, emptyList(), FolderSuggestionConfidence.MEDIUM)
        )
    }

    @Test
    fun `alias folder in another language is found instead of a duplicate`() {
        val facturas = folder(5L, "Facturas")

        assertEquals(
            FolderDecision.ExistingFolder(facturas, FolderDecision.Source.ALIAS),
            decide(DocumentCategoryKeys.INVOICE, listOf(folder(1L, "Vacaciones"), facturas))
        )
    }

    @Test
    fun `several alias folders are ambiguous in every order`() {
        val folders = listOf(folder(1L, "Faktury"), folder(2L, "Invoices"), folder(3L, "Dom"))

        listOf(folders, folders.reversed(), folders.drop(1) + folders.take(1)).forEach { order ->
            assertEquals(FolderDecision.Ambiguous, decide(DocumentCategoryKeys.INVOICE, order))
        }
    }

    @Test
    fun `memory wins over preference and preference wins over alias`() {
        val invoices = folder(1L, "Invoices")
        val home = folder(2L, "Dom")
        val projects = folder(3L, "Projekty")
        val folders = listOf(invoices, home, projects)

        assertEquals(
            FolderDecision.ExistingFolder(projects, FolderDecision.Source.MEMORY),
            decide(DocumentCategoryKeys.INVOICE, folders, memoryFolder = projects, preferredFolder = home)
        )
        assertEquals(
            FolderDecision.ExistingFolder(home, FolderDecision.Source.CATEGORY_PREFERENCE),
            decide(DocumentCategoryKeys.INVOICE, folders, preferredFolder = home)
        )
    }

    @Test
    fun `preference also settles an alias tie`() {
        val faktury = folder(1L, "Faktury")
        val folders = listOf(faktury, folder(2L, "Invoices"))

        assertEquals(
            FolderDecision.ExistingFolder(faktury, FolderDecision.Source.CATEGORY_PREFERENCE),
            decide(DocumentCategoryKeys.INVOICE, folders, preferredFolder = faktury)
        )
    }

    @Test
    fun `remembered or preferred folder that no longer exists is skipped`() {
        val deleted = folder(9L, "Stare")

        assertEquals(
            FolderDecision.ProposedCategory(DocumentCategoryKeys.RECEIPT),
            decide(DocumentCategoryKeys.RECEIPT, listOf(folder(1L, "Dom")), memoryFolder = deleted)
        )
        assertEquals(
            FolderDecision.ProposedCategory(DocumentCategoryKeys.RECEIPT),
            decide(DocumentCategoryKeys.RECEIPT, listOf(folder(1L, "Dom")), preferredFolder = deleted)
        )
    }

    @Test
    fun `other and unknown categories and hidden confidence decide nothing`() {
        val folders = listOf(folder(1L, "Other"))

        assertEquals(FolderDecision.None, decide(DocumentCategoryKeys.OTHER, folders))
        assertEquals(FolderDecision.None, decide("future_document_type", folders))
        assertEquals(
            FolderDecision.None,
            decide(DocumentCategoryKeys.INVOICE, listOf(folder(1L, "Invoices")), FolderSuggestionConfidence.NOT_ALLOWED)
        )
    }

    private fun decide(
        categoryKey: String,
        folders: List<FolderItem>,
        confidence: FolderSuggestionConfidence = FolderSuggestionConfidence.HIGH,
        memoryFolder: FolderItem? = null,
        preferredFolder: FolderItem? = null
    ): FolderDecision = FolderDecisionPolicy.decide(categoryKey, confidence, folders, memoryFolder, preferredFolder)

    private fun folder(id: Long, name: String) = FolderItem(id, name, createdAt = 1L)
}
