package com.rafaelpaula.beamdocs.folders.domain.model

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import com.rafaelpaula.beamdocs.folders.domain.classifier.CategoryFolderAliases

/**
 * The colour slot of a folder (S3-B3a1, Rafael 2026-12-09, decision D4): one of six, chosen
 * automatically from the folder id and from nothing else. The slot is a number only; the colours
 * belong to the UI theme, and one mapping in the document feature joins the two. Unfiled documents
 * have no slot and use the neutral pair. Folders with ids six apart share a slot by design.
 */
enum class FolderColorSlot { One, Two, Three, Four, Five, Six }

/**
 * The slot of [folderId]: `floorMod(id - 1, 6)`, so ids 1..6 take the six slots in order and id 7
 * starts again at the first. Any id, including 0 and a negative one, gets a valid slot.
 * (observed) An id is not kept across a restore, so a restored folder may get another colour.
 */
fun folderColorSlotOf(folderId: Long): FolderColorSlot {
    val slots = FolderColorSlot.entries
    return slots[Math.floorMod(folderId - 1, slots.size.toLong()).toInt()]
}

/**
 * The glyph of a folder (S3-B3a2, Rafael 2026-12-09, decision D3): chosen automatically from the
 * folder name and from nothing else, in the order of the word table of `BeamDocs_Project_Memory.md`
 * -> Foldery. [Folder] is the glyph of every name the table does not hold. Unfiled documents have no
 * name-based glyph: their fixed visual (the archive glyph) is not an entry here. Which vector draws a
 * glyph belongs to the UI; one mapping in the document feature joins the two.
 */
enum class FolderGlyph {
    Receipt,
    Contract,
    Percent,
    Pencil,
    Heart,
    Wallet,
    Umbrella,
    Envelope,
    Car,
    Briefcase,
    House,
    ShieldCheck,
    Folder
}

/**
 * The glyph of [folderName]. The whole name, compared by [CategoryFolderAliases.matchKey] (NFKC,
 * lowercase, collapsed whitespace, diacritics kept), is looked up first in the Smart alias table for
 * the eleven category keys of [SMART_FOLDER_GLYPHS], in that order, through
 * [CategoryFolderAliases.matches], then in [EVERYDAY_FOLDER_GLYPHS]. No partial match, no stemming:
 * `Faktury 2025` gets [FolderGlyph.Folder]. A rename changes the glyph; the colour follows the id.
 * The rule only reads the alias table: it never files, suggests or learns anything.
 */
fun folderGlyphOf(folderName: String): FolderGlyph {
    SMART_FOLDER_GLYPHS.firstOrNull { (categoryKey, _) -> CategoryFolderAliases.matches(categoryKey, folderName) }
        ?.let { (_, glyph) -> return glyph }
    return EVERYDAY_GLYPH_BY_MATCH_KEY[CategoryFolderAliases.matchKey(folderName)] ?: FolderGlyph.Folder
}

/** The Smart category keys whose aliases give a glyph, in lookup order. Never `Other`. */
internal val SMART_FOLDER_GLYPHS: List<Pair<String, FolderGlyph>> = listOf(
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

/** Everyday topics the Smart table does not name; owned by the glyph rule, never by Smart. */
internal val EVERYDAY_FOLDER_GLYPHS: Map<FolderGlyph, List<String>> = mapOf(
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

private val EVERYDAY_GLYPH_BY_MATCH_KEY: Map<String, FolderGlyph> =
    EVERYDAY_FOLDER_GLYPHS.flatMap { (glyph, names) -> names.map { CategoryFolderAliases.matchKey(it) to glyph } }.toMap()
