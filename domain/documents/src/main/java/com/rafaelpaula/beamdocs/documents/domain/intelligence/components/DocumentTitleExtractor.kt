package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.semanticConfidence

class DocumentTitleExtractor {
    fun extract(type: DocumentType, text: OcrDocumentText): String? = when (type) {
        DocumentType.BANK -> when {
            text.matchingReady.contains("umsatzdetails") -> "Umsatzdetails"
            text.matchingReady.contains("dyspozycja wkladow") &&
                text.matchingReady.contains("wypadek smierci") ->
                "Dyspozycja wkladow na wypadek smierci"
            text.matchingReady.contains("dyspozycja wkladow") -> "Dyspozycja wkladow"
            else -> null
        }
        DocumentType.TAX -> when {
            text.matchingReady.contains("fatca") &&
                text.matchingReady.contains("crs") &&
                (text.matchingReady.contains("self certification") ||
                    text.matchingReady.contains("self-certification")) ->
                "FATCA CRS Self-certification"
            else -> null
        }
        DocumentType.OFFICIAL_LETTER -> when {
            text.matchingReady.contains("verwarnung mit anhorung") -> "Verwarnung mit Anhorung"
            text.matchingReady.contains("zahlungsaufforderung") -> "Zahlungsaufforderung"
            text.matchingReady.contains("rejestru dluznikow big") ||
                text.matchingReady.contains("powiadomienie o wpisaniu") ->
                "Powiadomienie o wpisaniu do rejestru dluznikow"
            text.matchingReady.contains("pelnomocnictwo pocztowe") ||
                looksLikePostalAuthorizationTitle(text.matchingReady) -> "Pelnomocnictwo pocztowe"
            text.matchingReady.contains("pelnomocnictwo") -> "Pelnomocnictwo"
            text.matchingReady.contains("upowaznienie") -> "Upowaznienie"
            else -> null
        }
        else -> null
    }.orRegulationTitle(type, text)

    private fun String?.orRegulationTitle(type: DocumentType, text: OcrDocumentText): String? =
        this ?: when (type) {
            DocumentType.OFFICIAL_LETTER,
            DocumentType.CONTRACT -> text.lines
                .asSequence()
                .filter { it.lineIndex < HEADER_LINE_COUNT }
                .mapNotNull(::regulationTitleForHeaderLine)
                .firstOrNull()
            else -> null
        }

    private fun regulationTitleForHeaderLine(line: com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine): String? =
        when {
            line.normalized.contains("beforderungsbedingungen") -> "Beforderungsbedingungen"
            line.normalized.contains("allgemeine geschaftsbedingungen") -> "Allgemeine Geschaftsbedingungen"
            AGB_REGEX.containsMatchIn(line.normalized) -> "AGB"
            line.normalized.contains("ogolne warunki") -> "Ogolne warunki"
            line.normalized.contains("terms and conditions") -> "Terms and Conditions"
            STATUT_REGEX.containsMatchIn(line.normalized) -> "Statut"
            SATZUNG_REGEX.containsMatchIn(line.normalized) -> "Satzung"
            line.normalized.contains("regulamin") -> "Regulamin"
            else -> null
        }

    private fun looksLikePostalAuthorizationTitle(text: String): Boolean =
        Regex("\\bpelno?n?mocn\\w*\\s+poczt\\w*\\b").containsMatchIn(text)

    internal companion object {
        /**
         * Curated titles come from a closed phrase list, a strong anchor, but
         * their position is not tracked, so layout stays neutral.
         */
        val CURATED_TITLE_CONFIDENCE: SemanticConfidenceScore = semanticConfidence(
            inputQuality = 0.8f,
            anchorStrength = 0.95f,
            formatValidity = 0.9f,
            layoutConsistency = 0.6f,
            crossFieldConsistency = 0.8f
        )

        private const val HEADER_LINE_COUNT = 6
        private val AGB_REGEX = Regex("\\bagb\\b")
        private val STATUT_REGEX = Regex("\\bstatut\\b")
        private val SATZUNG_REGEX = Regex("\\bsatzung\\b")
    }
}
