package com.rafaelpaula.beamdocs.folders.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderSuggestionPolicyTest {
    @Test
    fun `allowlisted category with high confidence is folderable`() {
        assertEquals(
            FolderSuggestion.Allowed(DocumentCategoryKeys.INVOICE),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentCategoryKeys.INVOICE,
                confidence = FolderSuggestionConfidence.from(SuggestionStrength.HIGH)
            )
        )
    }

    @Test
    fun `new intelligence category keys with high confidence are folderable`() {
        listOf(
            DocumentCategoryKeys.INSURANCE,
            DocumentCategoryKeys.OFFICIAL_LETTER,
            DocumentCategoryKeys.CAR,
            DocumentCategoryKeys.WORK
        ).forEach { categoryKey ->
            assertEquals(
                FolderSuggestion.Allowed(categoryKey),
                FolderSuggestionPolicy.computeFolderSuggestion(
                    categoryKey = categoryKey,
                    confidence = FolderSuggestionConfidence.HIGH
                )
            )
        }
    }

    @Test
    fun `allowlisted category with medium confidence is folderable`() {
        assertEquals(
            FolderSuggestion.Allowed(DocumentCategoryKeys.INVOICE),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentCategoryKeys.INVOICE,
                confidence = FolderSuggestionConfidence.from(SuggestionStrength.MEDIUM)
            )
        )
    }

    @Test
    fun `allowlisted category below medium confidence is not folderable`() {
        listOf(SuggestionStrength.LOW, null).forEach { strength ->
            assertEquals(
                FolderSuggestion.None,
                FolderSuggestionPolicy.computeFolderSuggestion(
                    categoryKey = DocumentCategoryKeys.INVOICE,
                    confidence = FolderSuggestionConfidence.from(strength)
                )
            )
        }
    }

    @Test
    fun `visible analysis confidence is folderable while hidden confidence is not`() {
        assertEquals(
            FolderSuggestion.Allowed(DocumentCategoryKeys.BANK),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentCategoryKeys.BANK,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(0.91f)
            )
        )
        assertEquals(
            FolderSuggestion.Allowed(DocumentCategoryKeys.BANK),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentCategoryKeys.BANK,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(0.69f)
            )
        )
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentCategoryKeys.BANK,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(0.39f)
            )
        )
    }

    @Test
    fun `binary high confidence factory does not infer medium confidence`() {
        assertEquals(
            FolderSuggestionConfidence.HIGH,
            FolderSuggestionConfidence.fromHighConfidence(true)
        )
        assertEquals(
            FolderSuggestionConfidence.NOT_ALLOWED,
            FolderSuggestionConfidence.fromHighConfidence(false)
        )
    }

    @Test
    fun `other category is never folderable even with high confidence`() {
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentCategoryKeys.OTHER,
                confidence = FolderSuggestionConfidence.HIGH
            )
        )
    }

    @Test
    fun `unknown future category is not folderable`() {
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = "future_document_type",
                confidence = FolderSuggestionConfidence.HIGH
            )
        )
    }

    @Test
    fun `unknown category remains outside the folderable alias contract`() {
        assertEquals(
            listOf("Other", "Sonstiges", "Inne"),
            CategoryFolderAliases.aliasesFor("future_document_type")
        )
        assertEquals(false, FolderSuggestionPolicy.isFolderableCategory("future_document_type"))
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = "future_document_type",
                confidence = FolderSuggestionConfidence.HIGH
            )
        )
    }

    @Test
    fun `new folder may be proposed only for seven categories at high confidence`() {
        val proposable = listOf(
            DocumentCategoryKeys.INVOICE,
            DocumentCategoryKeys.RECEIPT,
            DocumentCategoryKeys.CONTRACT,
            DocumentCategoryKeys.TAX,
            DocumentCategoryKeys.NOTE,
            DocumentCategoryKeys.MEDICAL,
            DocumentCategoryKeys.BANK
        )
        proposable.forEach { categoryKey ->
            assertEquals(
                FolderSuggestion.Allowed(categoryKey),
                FolderSuggestionPolicy.computeNewFolderProposal(categoryKey, FolderSuggestionConfidence.HIGH)
            )
            assertEquals(
                FolderSuggestion.None,
                FolderSuggestionPolicy.computeNewFolderProposal(categoryKey, FolderSuggestionConfidence.MEDIUM)
            )
        }
    }

    @Test
    fun `alias-only categories reach existing folders but never propose a new one`() {
        listOf(
            DocumentCategoryKeys.INSURANCE,
            DocumentCategoryKeys.OFFICIAL_LETTER,
            DocumentCategoryKeys.CAR,
            DocumentCategoryKeys.WORK,
            DocumentCategoryKeys.OTHER,
            "future_document_type"
        ).forEach { categoryKey ->
            assertEquals(
                FolderSuggestion.None,
                FolderSuggestionPolicy.computeNewFolderProposal(categoryKey, FolderSuggestionConfidence.HIGH)
            )
        }
    }

    @Test
    fun `conflicted signal proposes no new folder`() {
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeNewFolderProposal(
                DocumentCategoryKeys.INVOICE,
                FolderSuggestionConfidence.HIGH,
                hasConflicts = true
            )
        )
    }

    @Test
    fun `conflicted signal is not folderable`() {
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentCategoryKeys.BANK,
                confidence = FolderSuggestionConfidence.MEDIUM,
                hasConflicts = true
            )
        )
    }
}
