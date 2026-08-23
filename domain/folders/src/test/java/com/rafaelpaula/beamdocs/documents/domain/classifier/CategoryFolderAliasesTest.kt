package com.rafaelpaula.beamdocs.documents.domain.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryFolderAliasesTest {

    @Test
    fun aliasesFor_invoice_returnsKnownLocalizedNames() {
        val actualAliases = CategoryFolderAliases.aliasesFor(DocumentCategoryKeys.INVOICE)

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
        assertTrue(CategoryFolderAliases.matches(DocumentCategoryKeys.RECEIPT, "paragony"))
        assertTrue(CategoryFolderAliases.matches(DocumentCategoryKeys.RECEIPT, "PARAGONY"))
        assertTrue(CategoryFolderAliases.matches(DocumentCategoryKeys.RECEIPT, "  Belege  "))
    }

    @Test
    fun matches_doesNotCrossCategories() {
        assertFalse(CategoryFolderAliases.matches(DocumentCategoryKeys.INVOICE, "Paragony"))
        assertFalse(CategoryFolderAliases.matches(DocumentCategoryKeys.TAX, "Umowy"))
    }

    @Test
    fun matches_returnsFalseForBlankFolderName() {
        assertFalse(CategoryFolderAliases.matches(DocumentCategoryKeys.INVOICE, ""))
        assertFalse(CategoryFolderAliases.matches(DocumentCategoryKeys.INVOICE, "   "))
    }

    @Test
    fun matches_receiptAliasOverlap_isResolvedByCategoryKey() {
        assertTrue(CategoryFolderAliases.matches(DocumentCategoryKeys.RECEIPT, "Rachunki"))
        assertTrue(CategoryFolderAliases.matches(DocumentCategoryKeys.INVOICE, "Rachunki"))
        assertFalse(CategoryFolderAliases.matches(DocumentCategoryKeys.TAX, "Rachunki"))
    }
}
