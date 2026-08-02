package com.rafaelpaula.beamdocs.signatures.domain.model

/**
 * Lowercased substrings that hint at a signature field in OCR'd text, covering
 * the app's 7 UI languages (de, pl, es, fr, it, nl, pt) plus English. Kept as a
 * pure list (no Android) so it can be unit-tested and shared by the OCR scan.
 *
 * Matching is `contains`, so entries stay short and lowercase.
 */
object SignatureFieldKeywords {
    val ALL: List<String> = listOf(
        // en / fr
        "signature",
        "signed by",
        "sign here",
        "signé",
        // de
        "unterschrift",
        "unterzeichnet",
        // pl
        "podpis",
        "data i podpis",
        "miejscowość i data",
        "sygnatura",
        // es / it
        "firma",
        "firmado",
        "firmato",
        // nl
        "handtekening",
        "ondertekend",
        // pt
        "assinatura",
        "assinado"
    )

    fun matches(text: String): Boolean {
        val normalized = text.lowercase()
        return ALL.any { normalized.contains(it) }
    }
}
