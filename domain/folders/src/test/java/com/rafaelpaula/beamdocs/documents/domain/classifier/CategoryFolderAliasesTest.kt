package com.rafaelpaula.beamdocs.documents.domain.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryFolderAliasesTest {

    @Test
    fun aliasesFor_invoice_returnsKnownLocalizedNames() {
        val actualAliases = CategoryFolderAliases.aliasesFor(DocumentClassifier.KEY_INVOICE)

        assertEquals(listOf("Invoices", "Rechnungen", "Faktury", "Rachunki"), actualAliases)
    }

    @Test
    fun aliasesFor_unknownCategory_fallsBackToOtherAliases() {
        val expectedOtherAliases = listOf("Other", "Sonstiges", "Inne")

        assertEquals(expectedOtherAliases, CategoryFolderAliases.aliasesFor("non_existing"))
        assertEquals(expectedOtherAliases, CategoryFolderAliases.aliasesFor(null))
        assertEquals(expectedOtherAliases, CategoryFolderAliases.aliasesFor(""))
    }

    @Test
    fun matches_isCaseInsensitive() {
        assertTrue(CategoryFolderAliases.matches(DocumentClassifier.KEY_RECEIPT, "paragony"))
        assertTrue(CategoryFolderAliases.matches(DocumentClassifier.KEY_RECEIPT, "PARAGONY"))
        assertTrue(CategoryFolderAliases.matches(DocumentClassifier.KEY_RECEIPT, "  Belege  "))
    }

    @Test
    fun matches_doesNotCrossCategories() {
        assertFalse(CategoryFolderAliases.matches(DocumentClassifier.KEY_INVOICE, "Paragony"))
        assertFalse(CategoryFolderAliases.matches(DocumentClassifier.KEY_TAX, "Umowy"))
    }

    @Test
    fun matches_returnsFalseForBlankFolderName() {
        assertFalse(CategoryFolderAliases.matches(DocumentClassifier.KEY_INVOICE, ""))
        assertFalse(CategoryFolderAliases.matches(DocumentClassifier.KEY_INVOICE, "   "))
    }

    @Test
    fun matches_receiptAliasOverlap_isResolvedByCategoryKey() {
        assertTrue(CategoryFolderAliases.matches(DocumentClassifier.KEY_RECEIPT, "Rachunki"))
        assertTrue(CategoryFolderAliases.matches(DocumentClassifier.KEY_INVOICE, "Rachunki"))
        assertFalse(CategoryFolderAliases.matches(DocumentClassifier.KEY_TAX, "Rachunki"))
    }
}
