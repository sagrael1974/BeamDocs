package com.rafaelpaula.beamdocs.documents.domain.classifier

/**
 * Cross-language aliases for category folders.
 *
 * Smart Organization classifies documents into stable English category keys
 * (see [DocumentCategoryKeys]). When the app needs to find or reuse a folder for
 * a given category, the user may have created it in a different language than
 * the current UI locale. These aliases let folder lookup match an existing
 * `Rachunki`/`Receipts`/`Belege`/`Paragony` folder for the `receipt` category
 * without creating a duplicate after a language change.
 *
 * Stay strictly data-only: never tie to localized UI strings or to
 * [java.util.Locale.getDefault] inside the domain layer.
 */
object CategoryFolderAliases {

    private val ALIASES: Map<String, List<String>> = mapOf(
        DocumentCategoryKeys.INVOICE to listOf("Invoices", "Rechnungen", "Faktury", "Rachunki"),
        DocumentCategoryKeys.RECEIPT to listOf("Receipts", "Belege", "Rachunki", "Paragony"),
        DocumentCategoryKeys.CONTRACT to listOf("Contracts", "Verträge", "Umowy"),
        DocumentCategoryKeys.TAX to listOf("Taxes", "Steuern", "Podatki"),
        DocumentCategoryKeys.NOTE to listOf("Notes", "Notizen", "Notatki"),
        DocumentCategoryKeys.MEDICAL to listOf(
            "Medical",
            "Medical Documents",
            "Medyczne",
            "Dokumenty medyczne",
            "Gesundheit",
            "Medizinisch"
        ),
        DocumentCategoryKeys.BANK to listOf(
            "Bank",
            "Banking",
            "Bank Documents",
            "Bankowe",
            "Dokumenty bankowe",
            "Bankunterlagen"
        )
    )

    private val OTHER_ALIASES: List<String> = listOf("Other", "Sonstiges", "Inne")

    /**
     * Returns known folder name aliases for the given stable [categoryKey].
     * Unknown keys fall back to the "other" aliases so legacy/manual categories
     * still avoid duplicates against existing "Other"-style folders.
     */
    fun aliasesFor(categoryKey: String?): List<String> {
        if (categoryKey.isNullOrBlank()) return OTHER_ALIASES
        return ALIASES[categoryKey] ?: OTHER_ALIASES
    }

    /**
     * Returns true when [folderName] matches any known alias for [categoryKey]
     * (case-insensitive).
     */
    fun matches(categoryKey: String?, folderName: String): Boolean {
        val trimmed = folderName.trim()
        if (trimmed.isEmpty()) return false
        return aliasesFor(categoryKey).any { it.equals(trimmed, ignoreCase = true) }
    }
}
