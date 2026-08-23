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
    fun aliasesFor_everyFolderableCategory_containsEnglishPolishAndGermanNames() {
        val expectedAliasesByCategory = mapOf(
            DocumentCategoryKeys.INVOICE to listOf("Invoices", "Faktury", "Rechnungen"),
            DocumentCategoryKeys.RECEIPT to listOf("Receipts", "Rachunki", "Belege"),
            DocumentCategoryKeys.CONTRACT to listOf("Contracts", "Umowy", "Verträge"),
            DocumentCategoryKeys.TAX to listOf("Taxes", "Podatki", "Steuern"),
            DocumentCategoryKeys.NOTE to listOf("Notes", "Notatki", "Notizen"),
            DocumentCategoryKeys.MEDICAL to listOf("Medical", "Dokumenty medyczne", "Gesundheit"),
            DocumentCategoryKeys.BANK to listOf("Bank", "Dokumenty bankowe", "Bankunterlagen"),
            DocumentCategoryKeys.INSURANCE to listOf("Insurance", "Ubezpieczenia", "Versicherungen"),
            DocumentCategoryKeys.OFFICIAL_LETTER to listOf("Official letters", "Pisma urzędowe", "Behördenschreiben"),
            DocumentCategoryKeys.CAR to listOf("Car", "Samochód", "Auto"),
            DocumentCategoryKeys.WORK to listOf("Work", "Praca", "Arbeit")
        )

        expectedAliasesByCategory.forEach { (categoryKey, expectedAliases) ->
            val aliases = CategoryFolderAliases.aliasesFor(categoryKey)

            assertTrue(FolderSuggestionPolicy.isFolderableCategory(categoryKey))
            assertTrue("$categoryKey must not fall back to Other aliases", aliases.any { it !in otherAliases })
            expectedAliases.forEach { expectedAlias -> assertTrue(aliases.contains(expectedAlias)) }
        }
    }

    @Test
    fun aliasesFor_unknownCategory_fallsBackToOtherAliases() {
        assertEquals(otherAliases, CategoryFolderAliases.aliasesFor("non_existing"))
        assertEquals(otherAliases, CategoryFolderAliases.aliasesFor(null))
        assertEquals(otherAliases, CategoryFolderAliases.aliasesFor(""))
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

    private companion object {
        val otherAliases = listOf("Other", "Sonstiges", "Inne")
    }
}
