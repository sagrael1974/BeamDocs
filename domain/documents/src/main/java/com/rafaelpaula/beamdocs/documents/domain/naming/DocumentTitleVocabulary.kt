package com.rafaelpaula.beamdocs.documents.domain.naming

/**
 * Closed vocabulary of document title families in the eight supported languages:
 * the words that make a header line a title (`Kontoauszug`, `Umowa najmu`,
 * `Avis de taxe foncière`) rather than a name, an address or a sentence.
 *
 * Receipt headers (`Paragon fiskalny`, `Kassenbon`) are deliberately absent: a
 * till slip is named by its issuer or its type, never by its header.
 *
 * Matching uses [NamingTextKeys.dictionaryKey] words. A stem of up to four
 * letters must be the whole word, five letters must start it, and longer stems
 * may sit anywhere in it, which covers compounds such as
 * `Nebenkostenabrechnung` or `Huurovereenkomst`.
 */
internal object DocumentTitleVocabulary {

    fun hasFamilyWord(value: String): Boolean =
        words(value).any { word ->
            notFamily.none { word.startsWith(it) } && stems.any { stem -> word.matchesStem(stem) }
        }

    /** The dictionary-key words of [value]; the unit every closed title table matches on. */
    fun words(value: String): List<String> =
        NamingTextKeys.dictionaryKey(value).split(NON_LETTER).filter { it.isNotEmpty() }

    /** Whether the dictionary-key [word] carries [stem], by the length rule above. */
    fun String.matchesStem(stem: String): Boolean = when {
        stem.length <= 4 -> this == stem
        stem.length == 5 -> startsWith(stem)
        else -> contains(stem)
    }

    private val NON_LETTER = Regex("[^\\p{L}]+")

    /**
     * Words a long stem matches inside but that name no document: `doswiadczenie` (experience)
     * holds `swiadczen` of `zaswiadczenie` (S4.0 smoke, a CV section heading); `reservados`
     * (`Todos los derechos reservados`, a footer) holds `reserva` (S4.2b).
     */
    private val notFamily: Set<String> = setOf("doswiadczen", "reservad")

    private val stems: Set<String> = setOf(
        // English
        "invoice", "bill", "statement", "confirmation", "certificate", "agreement", "contract", "policy",
        "notice", "assessment", "settlement", "referral", "prescription", "reminder", "report",
        "application", "declaration", "authorisation", "authorization", "terms", "conditions",
        "estimate", "quotation", "notification", "decision", "payslip", "tenancy", "lease", "manual",
        "reservation",
        // Polish
        "faktur", "rachunek", "wyciag", "potwierdzen", "zaswiadczen", "swiadectw", "umowa", "umowy",
        "polis", "decyzj", "wezwani", "rozliczen", "skierowan", "recepta", "zawiadomien", "powiadomien",
        "pelnomocn", "upowaznien", "wniosek", "oswiadczen", "deklaracj", "regulamin", "aneks", "protokol",
        "harmonogram", "raport", "instrukcj", "rezerwacj",
        // German
        "rechnung", "bescheid", "auszug", "vertrag", "versicherung", "police", "bestatigung",
        "bescheinigung", "zeugnis", "uberweisung", "mahnung", "kundigung", "antrag", "erklarung",
        "vollmacht", "bedingungen", "protokoll", "aufforderung", "verwarnung", "mitteilung", "bericht",
        "satzung", "anleitung", "reservierung",
        // Spanish
        "factura", "extracto", "justificante", "certificado", "contrato", "poliza", "liquidacion",
        "notificacion", "volante", "derivacion", "receta", "declaracion", "solicitud", "autorizacion",
        "informe", "resguardo", "requerimiento", "recordatorio", "presupuesto", "resolucion", "reserva",
        // French
        "facture", "releve", "attestation", "certificat", "contrat", "bail", "avis", "regularisation",
        "lettre", "ordonnance", "procuration", "quittance", "echeancier", "rappel", "devis", "avenant",
        "rapport",
        // Italian
        "fattura", "estratto", "conferma", "certificato", "contratto", "polizza", "avviso", "conguaglio",
        "rendiconto", "impegnativa", "ricetta", "dichiarazione", "autorizzazione", "delega", "bolletta",
        "lettera", "verbale", "accertamento", "sollecito", "preventivo", "provvedimento", "prenotazion",
        // Portuguese
        "fatura", "extrato", "comprovativo", "declaracao", "apolice", "nota", "liquidacao", "acerto",
        "credencial", "receita", "aviso", "autorizacao", "procuracao", "atestado", "orcamento",
        "relatorio", "decisao",
        // Dutch
        "factuur", "afschrift", "bevestiging", "verklaring", "certificaat", "overeenkomst", "polis",
        "aanslag", "afrekening", "verwijs", "recept", "aanmaning", "machtiging", "attest", "beschikking",
        "herinnering", "offerte", "jaaropgave", "loonstrook", "gebruiksaanwijzing", "handleiding",
        "reservering"
    )
}
