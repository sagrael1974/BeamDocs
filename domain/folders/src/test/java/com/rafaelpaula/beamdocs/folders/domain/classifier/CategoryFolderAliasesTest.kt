package com.rafaelpaula.beamdocs.folders.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryFolderAliasesTest {

    @Test
    fun aliasesFor_invoice_returnsKnownLocalizedNames() {
        val actualAliases = CategoryFolderAliases.aliasesFor(DocumentCategoryKeys.INVOICE)

        assertEquals(
            listOf("Invoices", "Faktury", "Rechnungen", "Facturas", "Factures", "Fatture", "Faturas", "Facturen"),
            actualAliases
        )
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
    fun matches_rachunkiBelongsToReceiptOnly() {
        // `Rachunki` is the folder the app itself creates for receipts in Polish.
        assertTrue(CategoryFolderAliases.matches(DocumentCategoryKeys.RECEIPT, "Rachunki"))
        assertFalse(CategoryFolderAliases.matches(DocumentCategoryKeys.INVOICE, "Rachunki"))
    }

    @Test
    fun everyAlias_belongsToExactlyOneCategory() {
        val owners = folderableKeys.flatMap { key ->
            CategoryFolderAliases.aliasesFor(key).map { CategoryFolderAliases.matchKey(it) to key }
        }.groupBy({ it.first }, { it.second })

        assertEquals(emptyMap<String, List<String>>(), owners.filterValues { it.distinct().size > 1 })
    }

    @Test
    fun everyAppFolderName_inEightLanguages_isAnAliasOfItsCategory() {
        // Mirrors `category_folder_*` in core:ui values, -pl, -de, -es, -fr, -it, -pt, -nl.
        val appFolderNames = mapOf(
            DocumentCategoryKeys.INVOICE to listOf(
                "Invoices", "Faktury", "Rechnungen", "Facturas", "Factures", "Fatture", "Faturas", "Facturen"
            ),
            DocumentCategoryKeys.RECEIPT to listOf(
                "Receipts", "Rachunki", "Belege", "Recibos", "Reçus", "Ricevute", "Recibos", "Bonnen"
            ),
            DocumentCategoryKeys.CONTRACT to listOf(
                "Contracts", "Umowy", "Verträge", "Contratos", "Contrats", "Contratti", "Contratos", "Contracten"
            ),
            DocumentCategoryKeys.TAX to listOf(
                "Taxes", "Podatki", "Steuern", "Impuestos", "Impôts", "Tasse", "Impostos", "Belasting"
            ),
            DocumentCategoryKeys.NOTE to listOf("Notes", "Notatki", "Notizen", "Notas", "Notes", "Note", "Notas", "Notities"),
            DocumentCategoryKeys.MEDICAL to listOf(
                "Medical", "Dokumenty medyczne", "Gesundheit", "Medico", "Medical", "Medico", "Medico", "Medisch"
            ),
            DocumentCategoryKeys.BANK to listOf(
                "Bank", "Dokumenty bankowe", "Bankunterlagen", "Banco", "Banque", "Banca", "Banco", "Bank"
            ),
            DocumentCategoryKeys.INSURANCE to listOf(
                "Insurance", "Ubezpieczenia", "Versicherungen", "Seguros", "Assurances", "Assicurazioni",
                "Seguros", "Verzekeringen"
            ),
            DocumentCategoryKeys.OFFICIAL_LETTER to listOf(
                "Official letters", "Pisma urzędowe", "Behördenschreiben", "Cartas oficiales",
                "Courriers officiels", "Lettere ufficiali", "Cartas oficiais", "Officiële brieven"
            ),
            DocumentCategoryKeys.CAR to listOf("Car", "Samochód", "Auto", "Coche", "Voiture", "Auto", "Carro", "Auto"),
            DocumentCategoryKeys.WORK to listOf(
                "Work", "Praca", "Arbeit", "Trabajo", "Travail", "Lavoro", "Trabalho", "Werk"
            )
        )

        appFolderNames.forEach { (key, names) ->
            names.forEach { name -> assertTrue("$key: $name", CategoryFolderAliases.matches(key, name)) }
        }
    }

    @Test
    fun matches_normalizesCompositionAndWhitespaceButKeepsDiacritics() {
        assertTrue(CategoryFolderAliases.matches(DocumentCategoryKeys.CONTRACT, "Vertra\u0308ge"))
        assertTrue(CategoryFolderAliases.matches(DocumentCategoryKeys.OFFICIAL_LETTER, "pisma   URZĘDOWE"))
        assertFalse(CategoryFolderAliases.matches(DocumentCategoryKeys.CAR, "Samochod"))
        assertFalse(CategoryFolderAliases.matches(DocumentCategoryKeys.TAX, "Impots"))
    }

    private companion object {
        val otherAliases = listOf("Other", "Sonstiges", "Inne")
        val folderableKeys = listOf(
            DocumentCategoryKeys.INVOICE,
            DocumentCategoryKeys.RECEIPT,
            DocumentCategoryKeys.CONTRACT,
            DocumentCategoryKeys.TAX,
            DocumentCategoryKeys.NOTE,
            DocumentCategoryKeys.MEDICAL,
            DocumentCategoryKeys.BANK,
            DocumentCategoryKeys.INSURANCE,
            DocumentCategoryKeys.OFFICIAL_LETTER,
            DocumentCategoryKeys.CAR,
            DocumentCategoryKeys.WORK
        )
    }
}
