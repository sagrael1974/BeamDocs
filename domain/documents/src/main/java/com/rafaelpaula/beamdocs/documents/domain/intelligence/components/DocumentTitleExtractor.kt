package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText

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
    }

    private fun looksLikePostalAuthorizationTitle(text: String): Boolean =
        Regex("\\bpelno?n?mocn\\w*\\s+poczt\\w*\\b").containsMatchIn(text)
}
