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
    fun `new intelligence category keys with high confidence are folderable`() {
        listOf(
            DocumentClassifier.KEY_INSURANCE,
            DocumentClassifier.KEY_OFFICIAL_LETTER,
            DocumentClassifier.KEY_CAR,
            DocumentClassifier.KEY_WORK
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
            FolderSuggestion.Allowed(DocumentClassifier.KEY_INVOICE),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_INVOICE,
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
                    categoryKey = DocumentClassifier.KEY_INVOICE,
                    confidence = FolderSuggestionConfidence.from(strength)
                )
            )
        }
    }

    @Test
    fun `visible analysis confidence is folderable while hidden confidence is not`() {
        assertEquals(
            FolderSuggestion.Allowed(DocumentClassifier.KEY_BANK),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_BANK,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(0.91f)
            )
        )
        assertEquals(
            FolderSuggestion.Allowed(DocumentClassifier.KEY_BANK),
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_BANK,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(0.69f)
            )
        )
        assertEquals(
            FolderSuggestion.None,
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = DocumentClassifier.KEY_BANK,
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
                confidence = FolderSuggestionConfidence.MEDIUM,
                hasConflicts = true
            )
        )
    }
}
