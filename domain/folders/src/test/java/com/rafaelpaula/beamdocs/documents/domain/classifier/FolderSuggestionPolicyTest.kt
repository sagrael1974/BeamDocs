package com.rafaelpaula.beamdocs.documents.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderSuggestionPolicyTest {
    @Test
    fun `allowlisted category with high confidence is folderable`() {
        assertEquals(
            FolderSuggestion.Allowed(DocumentClassifier.KEY_INVOICE),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_INVOICE,
                confidence = FolderSuggestionConfidence.from(SuggestionStrength.HIGH)
            )
        )
    }

    @Test
    fun `allowlisted category without high confidence is not folderable`() {
        listOf(SuggestionStrength.MEDIUM, SuggestionStrength.LOW, null).forEach { strength ->
            assertEquals(
                FolderSuggestion.None,
                FolderSuggestionPolicy.computeFolderSuggestion(
                    categoryKey = DocumentClassifier.KEY_INVOICE,
                    confidence = FolderSuggestionConfidence.from(strength)
                )
            )
        }
    }

    @Test
    fun `detected analysis confidence is treated as high confidence`() {
        assertEquals(
            FolderSuggestion.Allowed(DocumentClassifier.KEY_BANK),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_BANK,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(0.91f)
            )
        )
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_BANK,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(0.69f)
            )
        )
    }

    @Test
    fun `other category is never folderable even with high confidence`() {
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_OTHER,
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
    fun `category that would label as other is not folderable through policy`() {
        assertEquals(
            listOf("Other", "Sonstiges", "Inne"),
            CategoryFolderAliases.aliasesFor("future_document_type")
        )
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = "future_document_type",
                confidence = FolderSuggestionConfidence.HIGH
            )
        )
    }

    @Test
    fun `conflicted signal is not folderable`() {
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_BANK,
                confidence = FolderSuggestionConfidence.HIGH,
                hasConflicts = true
            )
        )
    }
}
