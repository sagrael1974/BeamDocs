package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.naming.MedicalNeutralTitles
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivity

/**
 * The candidate privacy table of the OCR naming quality plan (Security/Privacy,
 * Supersedes 2026-09-26). Every name source asks this one table whether its
 * context admits it; the generic type label is admitted in every context.
 *
 * The context is the strictest of the category and the content evidence, so a
 * document misread as an invoice still cannot render a hospital header.
 */
internal enum class NamingPrivacyContext {
    ORDINARY,
    MEDICAL,
    IDENTITY;

    fun admitsIssuer(): Boolean = this == ORDINARY

    fun admitsTitle(title: String): Boolean = when (this) {
        ORDINARY -> true
        MEDICAL -> MedicalNeutralTitles.isNeutral(title)
        IDENTITY -> false
    }

    companion object {
        fun of(type: DocumentType, contentSensitivity: NamingSensitivity): NamingPrivacyContext = when {
            contentSensitivity == NamingSensitivity.IDENTITY -> IDENTITY
            type == DocumentType.MEDICAL || contentSensitivity == NamingSensitivity.MEDICAL -> MEDICAL
            else -> ORDINARY
        }
    }
}
