package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import java.text.Normalizer
import java.util.Locale

/**
 * One part of a suggested name. [fallback] replaces [text] when [text] does not
 * fit the name limit, so a long document title degrades to its type label. A
 * [shrinkable] segment (the issuer) yields trailing whole words to the others.
 */
internal data class NameSegment(
    val text: String,
    val fallback: String? = null,
    val shrinkable: Boolean = false
)

/**
 * Product rules for suggested document names.
 *
 * A proposal is `issuer · type/title` and never carries an automatically added
 * document date, period or import date: dates live in document metadata, and a
 * proposal only has to say what the document is and who sent it.
 */
internal object DocumentNamingPolicy {

    const val FALLBACK_NAME = "Scan"

    fun highConfidenceParts(
        type: DocumentType,
        issuer: String?,
        typeName: String,
        documentTitle: String?
    ): List<NameSegment> {
        val distinctTypeName = typeName.takeUnless { issuer.containsWholeWord(it) }
        val label = when (type) {
            DocumentType.BANK,
            DocumentType.TAX,
            in oneOffTypes -> documentTitle?.let { NameSegment(it, fallback = distinctTypeName) }
            else -> null
        } ?: distinctTypeName?.let(::NameSegment)
        return listOfNotNull(issuer?.let(::issuerSegment), label)
    }

    fun mediumConfidenceParts(
        type: DocumentType,
        issuer: String?,
        typeName: String,
        documentTitle: String?
    ): List<NameSegment> {
        val typeLabel = typeName.takeUnless {
            type == DocumentType.OTHER || issuer.containsWholeWord(it)
        }
        val label = documentTitle?.let { NameSegment(it, fallback = typeLabel) }
            ?: typeLabel?.let(::NameSegment)
        return listOfNotNull(issuer?.let(::issuerSegment), label)
            .ifEmpty { listOf(NameSegment(FALLBACK_NAME)) }
    }

    fun lowConfidenceParts(documentTitle: String?): List<NameSegment> =
        listOf(NameSegment(documentTitle ?: FALLBACK_NAME))

    /**
     * True when a shortened issuer must not end on [word]: a conjunction,
     * preposition or article (PL/DE/EN), or a bare symbol such as `&`. A full,
     * unshortened issuer keeps its own spelling.
     */
    fun isDanglingIssuerEnd(word: String): Boolean =
        word.endsWith(',') ||
            word.none(Char::isLetterOrDigit) ||
            word.lowercase(Locale.ROOT) in danglingIssuerWords

    private fun issuerSegment(issuer: String) = NameSegment(issuer, shrinkable = true)

    private fun String?.containsWholeWord(value: String): Boolean {
        if (this.isNullOrBlank() || value.isBlank()) return false

        val foldedIssuer = asciiFold(this)
        val foldedValue = asciiFold(value)
        return Regex("(^|[^A-Z0-9])${Regex.escape(foldedValue)}(?=$|[^A-Z0-9])")
            .containsMatchIn(foldedIssuer)
    }

    private fun asciiFold(value: String): String =
        Normalizer.normalize(value.replace("ł", "l").replace("Ł", "L"), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .uppercase(Locale.ROOT)

    private val danglingIssuerWords = setOf(
        // Polish
        "i", "oraz", "a", "lub", "albo", "w", "we", "z", "ze", "o", "dla", "na", "do", "od", "przy", "pod",
        // German
        "und", "u.", "oder", "für", "fur", "von", "vom", "zu", "zum", "zur", "mit", "bei", "im", "in", "am",
        "an", "auf", "aus", "der", "die", "das", "des", "dem", "den",
        // English
        "and", "or", "of", "for", "the", "at", "by", "to", "on"
    )

    private val oneOffTypes = setOf(
        DocumentType.CONTRACT,
        DocumentType.OFFICIAL_LETTER,
        DocumentType.WORK,
        DocumentType.CAR,
        DocumentType.NOTE
    )
}
