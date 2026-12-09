package com.rafaelpaula.beamdocs.folders.domain.model

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import com.rafaelpaula.beamdocs.folders.domain.classifier.CategoryFolderAliases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderAppearanceTest {

    @Test
    fun idsOneToSevenTakeTheSixSlotsInOrderThenStartAgain() {
        val slots = (1L..7L).map { folderColorSlotOf(it).ordinal }

        assertEquals(listOf(0, 1, 2, 3, 4, 5, 0), slots)
    }

    @Test
    fun idZeroAndNegativeIdsGetAValidSlot() {
        assertEquals(FolderColorSlot.Six, folderColorSlotOf(0L))
        assertEquals(FolderColorSlot.Five, folderColorSlotOf(-1L))
        assertEquals(FolderColorSlot.Six, folderColorSlotOf(-6L))
        listOf(Long.MIN_VALUE, Long.MAX_VALUE).forEach { id ->
            assertEquals("slot of $id", true, folderColorSlotOf(id) in FolderColorSlot.entries)
        }
    }

    @Test
    fun thereAreSixSlots() {
        assertEquals(6, FolderColorSlot.entries.size)
    }

    // G1 (a): the expected table is written here, independently of the production table.
    @Test
    fun everyListedNameGetsItsExpectedGlyph() {
        val wrong = EXPECTED.flatMap { (glyph, names) -> names.map { it to glyph } }
            .filter { (name, glyph) -> folderGlyphOf(name) != glyph }
            .map { (name, glyph) -> "$name: expected $glyph, got ${folderGlyphOf(name)}" }
        assertTrue("names with the wrong glyph: $wrong", wrong.isEmpty())
    }

    @Test
    fun theExpectedTableNamesTheElevenSmartKeysWithTwoNamesEach() {
        assertEquals(ELEVEN_KEYS.keys, SMART_EXAMPLES.keys)
        SMART_EXAMPLES.forEach { (key, names) -> assertTrue("$key has ${names.size} examples", names.size >= 2) }
        assertEquals(13, FolderGlyph.entries.size)
    }

    // G1 (b): every alias the Smart table holds for the eleven keys gets that key's glyph.
    @Test
    fun everySmartAliasOfTheElevenKeysGetsItsKeysGlyph() {
        val wrong = ELEVEN_KEYS.flatMap { (key, glyph) ->
            CategoryFolderAliases.aliasesFor(key).also { assertTrue("$key has no aliases", it.isNotEmpty()) }
                .filter { folderGlyphOf(it) != glyph }
                .map { "$key/$it: expected $glyph, got ${folderGlyphOf(it)}" }
        }
        assertTrue("aliases with the wrong glyph: $wrong", wrong.isEmpty())
    }

    // G1 (c): no partial match, no stemming, no `Other` fallback, case and spaces do not count.
    @Test
    fun otherNamesPartialNamesAndTheEmptyNameGetTheFolderGlyph() {
        listOf("Other", "Inne", "Sonstiges", "Faktury 2025", "Samochod", "", "   ", "Wakacje 2025", "Różne")
            .forEach { assertEquals("'$it'", FolderGlyph.Folder, folderGlyphOf(it)) }
        assertEquals(FolderGlyph.Receipt, folderGlyphOf("  FAKTURY "))
        assertEquals(FolderGlyph.House, folderGlyphOf("  dom "))
        assertEquals(FolderGlyph.Envelope, folderGlyphOf("Pisma   URZĘDOWE"))
    }

    // G1 (d): no name of either table resolves to two glyphs.
    @Test
    fun noNameOfEitherTableClaimsTwoGlyphs() {
        val names = ELEVEN_KEYS.keys.flatMap(CategoryFolderAliases::aliasesFor) +
            EVERYDAY_FOLDER_GLYPHS.values.flatten() + EXPECTED.values.flatten()
        val clashes = names.distinct().mapNotNull { name ->
            val key = CategoryFolderAliases.matchKey(name)
            val smart = ELEVEN_KEYS.filter { (category, _) -> CategoryFolderAliases.matches(category, name) }.values
            val everyday = EVERYDAY_FOLDER_GLYPHS.filter { (_, words) -> words.any { CategoryFolderAliases.matchKey(it) == key } }.keys
            val glyphs = (smart + everyday).toSet()
            "$name -> $glyphs".takeIf { glyphs.size > 1 }
        }
        assertTrue("names that resolve to two glyphs: $clashes", clashes.isEmpty())
    }

    // G1 (e): the glyph follows the name, the colour slot follows the id.
    @Test
    fun aRenameChangesTheGlyphAndNeverTheSlot() {
        val id = 8L
        val before = folderColorSlotOf(id) to folderGlyphOf("Dom")
        val after = folderColorSlotOf(id) to folderGlyphOf("Podatki")

        assertEquals(FolderGlyph.House, before.second)
        assertEquals(FolderGlyph.Percent, after.second)
        assertEquals(before.first, after.first)
    }

    private companion object {
        val ELEVEN_KEYS: Map<String, FolderGlyph> = mapOf(
            DocumentCategoryKeys.INVOICE to FolderGlyph.Receipt,
            DocumentCategoryKeys.RECEIPT to FolderGlyph.Receipt,
            DocumentCategoryKeys.CONTRACT to FolderGlyph.Contract,
            DocumentCategoryKeys.TAX to FolderGlyph.Percent,
            DocumentCategoryKeys.NOTE to FolderGlyph.Pencil,
            DocumentCategoryKeys.MEDICAL to FolderGlyph.Heart,
            DocumentCategoryKeys.BANK to FolderGlyph.Wallet,
            DocumentCategoryKeys.INSURANCE to FolderGlyph.Umbrella,
            DocumentCategoryKeys.OFFICIAL_LETTER to FolderGlyph.Envelope,
            DocumentCategoryKeys.CAR to FolderGlyph.Car,
            DocumentCategoryKeys.WORK to FolderGlyph.Briefcase
        )

        /** At least two names per Smart key, from section 5 of the approved word table. */
        val SMART_EXAMPLES: Map<String, List<String>> = mapOf(
            DocumentCategoryKeys.INVOICE to listOf("Faktury", "Rechnungen", "Invoices"),
            DocumentCategoryKeys.RECEIPT to listOf("Paragony", "Rachunki", "Quittungen"),
            DocumentCategoryKeys.CONTRACT to listOf("Umowy", "Verträge"),
            DocumentCategoryKeys.TAX to listOf("Podatki", "Steuern"),
            DocumentCategoryKeys.NOTE to listOf("Notatki", "Notizen"),
            DocumentCategoryKeys.MEDICAL to listOf("Medyczne", "Dokumenty medyczne", "Gesundheit"),
            DocumentCategoryKeys.BANK to listOf("Bankowe", "Bank", "Bankunterlagen"),
            DocumentCategoryKeys.INSURANCE to listOf("Ubezpieczenia", "Versicherungen"),
            DocumentCategoryKeys.OFFICIAL_LETTER to listOf("Pisma urzędowe", "Behördenschreiben"),
            DocumentCategoryKeys.CAR to listOf("Samochód", "Auto"),
            DocumentCategoryKeys.WORK to listOf("Praca", "Arbeit")
        )

        /** Every everyday word of section 5, written out here. */
        val EVERYDAY_EXPECTED: Map<FolderGlyph, List<String>> = mapOf(
            FolderGlyph.Heart to listOf("Health", "Zdrowie"),
            FolderGlyph.Wallet to listOf(
                "Finance", "Finances", "Finanse", "Finanzen", "Finanzas", "Finanze", "Finanças", "Financiën"
            ),
            FolderGlyph.House to listOf(
                "Home", "Dom", "Zuhause", "Haus", "Casa", "Maison", "Huis", "Thuis", "Mieszkanie", "Wohnung"
            ),
            FolderGlyph.ShieldCheck to listOf(
                "Warranty", "Warranties", "Gwarancja", "Gwarancje", "Garantie", "Garantien", "Garanties",
                "Garantía", "Garantías", "Garanzia", "Garanzie", "Garantia", "Garantias"
            )
        )

        val EXPECTED: Map<FolderGlyph, List<String>> =
            (SMART_EXAMPLES.map { (key, names) -> ELEVEN_KEYS.getValue(key) to names } + EVERYDAY_EXPECTED.toList())
                .groupBy({ it.first }, { it.second }).mapValues { (_, lists) -> lists.flatten() }
    }
}
