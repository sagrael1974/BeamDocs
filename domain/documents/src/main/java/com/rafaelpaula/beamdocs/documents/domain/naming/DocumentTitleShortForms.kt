package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary.matchesStem

/**
 * Controlled shortening of recognised titles (pre-save slice S4.3). A closed table maps a title
 * family and a qualifier found in the title itself to one short name per language:
 * `DECYZJA W SPRAWIE WYMIARU PODATKU OD NIERUCHOMOŚCI` → `Decyzja podatkowa`,
 * `Instrukcja obsługi okapu podszafkowego` → `Instrukcja obsługi`.
 *
 * The table never recognises a title: it only renames a candidate the title extractor already
 * admitted, and the privacy policy still judges the printed title. A title no entry covers keeps
 * its printed form. An entry applies only when the printed title has more words than its short
 * form, so a title that already is short (`Grundsteuerbescheid`) is never rewritten.
 *
 * Matching uses [DocumentTitleVocabulary] words and its stem rule. [subject] is the subject line
 * printed under the title but not joined to it (`RELATIVE À LA TAXE FONCIÈRE`, policy A cost of
 * S4.2); it may choose the qualifier, but its text never reaches the name.
 */
internal object DocumentTitleShortForms {

    fun shorten(title: String, subject: String? = null): String? {
        val printed = DocumentTitleVocabulary.words(listOfNotNull(title, subject).joinToString(" "))
        return entries.firstOrNull { entry ->
            entry.requires.all { stems -> printed.any { word -> stems.any { word.matchesStem(it) } } } &&
                printed.size > DocumentTitleVocabulary.words(entry.shortForm).size
        }?.shortForm
    }

    /** Every short name of the table, for its contract test. */
    val shortForms: List<String> get() = entries.map { it.shortForm }

    /** One short name. Every group of [requires] must be carried by some word of the printed title. */
    private class Entry(val shortForm: String, vararg val requires: List<String>)

    private val entries = listOf(
        // Tax decisions: the family word and a tax qualifier.
        Entry("Decyzja podatkowa", listOf("decyzj"), listOf("podatk")),
        Entry("Tax decision", listOf("decision"), listOf("tax")),
        Entry("Steuerbescheid", listOf("bescheid"), listOf("steuer")),
        Entry("Resolución tributaria", listOf("resolucion"), listOf("impuesto", "tributar")),
        Entry("Décision fiscale", listOf("decision"), listOf("taxe", "fiscale", "impot")),
        Entry("Provvedimento fiscale", listOf("provvedimento"), listOf("imposta", "fiscale", "tribut")),
        Entry("Decisão fiscal", listOf("decisao"), listOf("imposto", "fiscal", "tributar")),
        Entry("Belastingbeschikking", listOf("beschikking"), listOf("belasting")),
        // Instruction manuals: the family phrase itself; the product it names is left out.
        Entry("Instrukcja obsługi", listOf("instrukcj"), listOf("obslug")),
        Entry("Instruction manual", listOf("instruction"), listOf("manual")),
        Entry("Bedienungsanleitung", listOf("bedienungsanleitung")),
        Entry("Manual de instrucciones", listOf("manual"), listOf("instruccion")),
        Entry("Notice d'utilisation", listOf("notice"), listOf("utilisation")),
        Entry("Manuale d'uso", listOf("manuale"), listOf("uso")),
        Entry("Manual de instruções", listOf("manual"), listOf("instrucoes")),
        Entry("Gebruiksaanwijzing", listOf("gebruiksaanwijzing"))
    )
}
