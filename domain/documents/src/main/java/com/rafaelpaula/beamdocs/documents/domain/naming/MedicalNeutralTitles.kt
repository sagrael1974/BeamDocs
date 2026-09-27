package com.rafaelpaula.beamdocs.documents.domain.naming

/**
 * The only concrete titles a medical document may be named after: labels that
 * say what kind of paper it is without revealing a condition, a treatment or a
 * ward. The whole title must match; `Referral to oncology` is not neutral.
 */
internal object MedicalNeutralTitles {

    fun isNeutral(title: String): Boolean = NamingTextKeys.dictionaryKey(title) in labels

    private val labels: Set<String> = listOf(
        // English
        "Referral", "Referral letter", "Prescription", "Appointment confirmation", "Medical certificate",
        "Sick note",
        // Polish
        "Skierowanie", "Recepta", "Potwierdzenie wizyty", "Zaświadczenie lekarskie", "Zwolnienie lekarskie",
        // German
        "Überweisung", "Überweisungsschein", "Rezept", "Terminbestätigung", "Ärztliches Attest",
        "Arbeitsunfähigkeitsbescheinigung",
        // Spanish
        "Volante de derivación", "Derivación", "Receta", "Receta médica", "Confirmación de cita",
        "Certificado médico", "Justificante médico",
        // French
        "Lettre d'orientation", "Ordonnance", "Confirmation de rendez-vous", "Certificat médical",
        "Arrêt de travail",
        // Italian
        "Impegnativa", "Ricetta", "Ricetta medica", "Conferma appuntamento", "Certificato medico",
        // Portuguese
        "Credencial de referenciação", "Referenciação", "Receita", "Receita médica",
        "Confirmação de consulta", "Atestado médico",
        // Dutch
        "Verwijsbrief", "Verwijzing", "Recept", "Afspraakbevestiging", "Medische verklaring"
    ).mapTo(mutableSetOf(), NamingTextKeys::dictionaryKey)
}
