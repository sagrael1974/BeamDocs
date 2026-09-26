package com.rafaelpaula.beamdocs.documents.domain.naming

/**
 * Sensitivity of a document for naming, judged from its content rather than
 * only from its category, so a wrong category cannot unlock a sensitive header
 * (Security/Privacy, Supersedes 2026-09-26, OCR naming quality).
 */
enum class NamingSensitivity {
    NONE,

    /** Health evidence: a diagnosis, a patient, a clinic or a hospital. */
    MEDICAL,

    /** An identity document: passport, identity card, residence permit, driving licence. */
    IDENTITY
}

/**
 * Closed content markers for [NamingSensitivity]. Reads the accent-free,
 * lowercase matching text; nothing it sees is kept or reported.
 */
object NamingSensitivityEvidence {

    fun detect(matchingText: String): NamingSensitivity = when {
        IDENTITY_MARKERS.containsMatchIn(matchingText) -> NamingSensitivity.IDENTITY
        MEDICAL_MARKERS.containsMatchIn(matchingText) -> NamingSensitivity.MEDICAL
        else -> NamingSensitivity.NONE
    }

    private val IDENTITY_MARKERS = Regex(
        "\\b(?:" + listOf(
            "passport", "paszport\\w*", "reisepass", "pasaporte", "passeport", "passaporto", "passaporte",
            "paspoort", "identity card", "id card", "dowod osobisty", "personalausweis",
            "documento nacional de identidad", "carte (?:nationale )?d.identite", "carta d.identita",
            "cartao de cidadao", "identiteitskaart", "residence permit", "karta pobytu", "aufenthaltstitel",
            "titre de sejour", "permesso di soggiorno", "driving licen[cs]e", "prawo jazdy", "fuhrerschein",
            "permiso de conducir", "permis de conduire", "patente di guida", "carta de conducao", "rijbewijs"
        ).joinToString("|") + ")\\b"
    )

    private val MEDICAL_MARKERS = Regex(
        "\\b(?:" + listOf(
            "diagnos\\w*", "rozpoznani\\w*", "icd-?10", "pacjent\\w*", "patient\\w*", "paciente\\w*",
            "paziente\\w*", "oncolog\\w*", "onkolog\\w*", "szpital\\w*", "krankenhaus\\w*", "hospital\\w*",
            "hopital\\w*", "ospedal\\w*", "ziekenhuis\\w*", "clinic\\w*", "clinique\\w*", "klinik\\w*", "kliniek\\w*",
            "przychodni\\w*", "arztpraxis"
        ).joinToString("|") + ")\\b"
    )
}
