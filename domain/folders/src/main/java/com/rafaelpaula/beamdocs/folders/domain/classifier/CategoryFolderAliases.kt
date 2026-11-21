package com.rafaelpaula.beamdocs.folders.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.classifier.DocumentCategoryKeys
import java.text.Normalizer
import java.util.Locale

/**
 * Cross-language aliases for category folders.
 *
 * Smart Organization classifies documents into stable English category keys
 * (see [DocumentCategoryKeys]). When the app needs to find or reuse a folder for
 * a given category, the user may have created it in a different language than
 * the current UI locale. These aliases let folder lookup match an existing
 * `Faktury`/`Invoices`/`Rechnungen`/`Factures` folder for the `invoice` category
 * without creating a duplicate after a language change.
 *
 * Every alias belongs to exactly one category, and every folder name the app
 * itself proposes (`category_folder_*` in all eight locales) is an alias, so a
 * proposal never becomes a second folder for the same category. Matching uses
 * [matchKey]: NFKC, lowercase and collapsed whitespace, with diacritics kept.
 * A spelling without diacritics matches only when listed here explicitly.
 *
 * Stay strictly data-only: never tie to localized UI strings or to
 * [java.util.Locale.getDefault] inside the domain layer.
 */
object CategoryFolderAliases {

    private val ALIASES: Map<String, List<String>> = mapOf(
        DocumentCategoryKeys.INVOICE to listOf(
            "Invoices", "Faktury", "Rechnungen", "Facturas", "Factures", "Fatture", "Faturas", "Facturen"
        ),
        DocumentCategoryKeys.RECEIPT to listOf(
            "Receipts", "Rachunki", "Paragony", "Belege", "Quittungen", "Recibos", "Reçus", "Ricevute",
            "Scontrini", "Bonnen", "Kassabonnen"
        ),
        DocumentCategoryKeys.CONTRACT to listOf(
            "Contracts", "Umowy", "Verträge", "Contratos", "Contrats", "Contratti", "Contracten"
        ),
        DocumentCategoryKeys.TAX to listOf(
            "Taxes", "Podatki", "Steuern", "Impuestos", "Impôts", "Tasse", "Impostos", "Belasting", "Belastingen"
        ),
        DocumentCategoryKeys.NOTE to listOf("Notes", "Notatki", "Notizen", "Notas", "Note", "Notities"),
        DocumentCategoryKeys.MEDICAL to listOf(
            "Medical",
            "Medical Documents",
            "Medyczne",
            "Dokumenty medyczne",
            "Gesundheit",
            "Medizinisch",
            "Medico",
            "Médico",
            "Médical",
            "Salud",
            "Santé",
            "Salute",
            "Saúde",
            "Medisch",
            "Gezondheid"
        ),
        DocumentCategoryKeys.BANK to listOf(
            "Bank",
            "Banking",
            "Bank Documents",
            "Bankowe",
            "Dokumenty bankowe",
            "Bankunterlagen",
            "Banco",
            "Banque",
            "Banca"
        ),
        DocumentCategoryKeys.INSURANCE to listOf(
            "Insurance", "Ubezpieczenia", "Versicherungen", "Seguros", "Assurances", "Assicurazioni", "Verzekeringen"
        ),
        DocumentCategoryKeys.OFFICIAL_LETTER to listOf(
            "Official letters",
            "Pisma urzędowe",
            "Behördenschreiben",
            "Cartas oficiales",
            "Courriers officiels",
            "Lettere ufficiali",
            "Cartas oficiais",
            "Officiële brieven"
        ),
        DocumentCategoryKeys.CAR to listOf("Car", "Samochód", "Auto", "Coche", "Voiture", "Carro"),
        DocumentCategoryKeys.WORK to listOf("Work", "Praca", "Arbeit", "Trabajo", "Travail", "Lavoro", "Trabalho", "Werk")
    )

    private val OTHER_ALIASES: List<String> = listOf("Other", "Sonstiges", "Inne")

    private val WHITESPACE = Regex("\\s+")

    /**
     * Returns known folder name aliases for the given stable [categoryKey].
     * Folderable categories without configured aliases return no aliases rather
     * than incorrectly matching an "Other"-style folder. Unknown keys retain
     * the legacy fallback for manual categories.
     */
    fun aliasesFor(categoryKey: String?): List<String> {
        if (categoryKey.isNullOrBlank()) return OTHER_ALIASES
        return ALIASES[categoryKey]
            ?: if (FolderSuggestionPolicy.isFolderableCategory(categoryKey)) emptyList() else OTHER_ALIASES
    }

    /** Returns true when [folderName] matches any known alias for [categoryKey] by [matchKey]. */
    fun matches(categoryKey: String?, folderName: String): Boolean {
        val key = matchKey(folderName)
        if (key.isEmpty()) return false
        return aliasesFor(categoryKey).any { matchKey(it) == key }
    }

    /** NFKC, lowercase and collapsed whitespace; diacritics stay significant. */
    fun matchKey(name: String): String =
        Normalizer.normalize(name, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(WHITESPACE, " ")
            .trim()
}
