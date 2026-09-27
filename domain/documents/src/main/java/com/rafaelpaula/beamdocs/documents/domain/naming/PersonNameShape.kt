package com.rafaelpaula.beamdocs.documents.domain.naming

/**
 * The shape of a person's name and the words of an institution, as text
 * heuristics. `PrivacySafetyEvaluator` refuses a name-shaped value from a
 * suggestion; the title rule reads a name-shaped line next to a candidate as
 * a sign of recipient data (OCR naming quality plan, slice 8c). Both are
 * signals, not a recognition of who someone is.
 *
 * Correction memory keeps its own, stricter key rule on purpose.
 */
internal object PersonNameShape {

    /**
     * How strongly [value] has the shape of a name. [Strength.WEAK] covers
     * shapes that headers share: capitals (`ANNA TESTOWSKA`, but also a firm
     * name) and an initial (`A. Testowska`, `Anna T.`). The title context reads
     * a weak shape only together with other recipient data (slice 8c
     * follow-up); every other caller uses [looksLikePersonName].
     */
    enum class Strength { NONE, WEAK, STRONG }

    fun strength(value: String): Strength = when {
        looksLikePersonName(value) -> Strength.STRONG
        looksLikeCapitalisedName(value) || looksLikeInitialledName(value) -> Strength.WEAK
        else -> Strength.NONE
    }

    /** Two or three capitalised words of letters, short particles ignored. */
    fun looksLikePersonName(value: String): Boolean {
        val words = nameWords(value)

        return words.size in 2..3 &&
            words.all { word ->
                word.firstOrNull()?.isUpperCase() == true &&
                    word.drop(1).any(Char::isLowerCase)
            }
    }

    /** Two or three words in capitals only, short particles ignored. */
    private fun looksLikeCapitalisedName(value: String): Boolean {
        val words = nameWords(value)
        return words.size in 2..3 &&
            words.all { word -> word.all { it.isUpperCase() || it == '-' } }
    }

    /** One initial and one or two capitalised words: `A. Testowska`, `Anna T.`. */
    private fun looksLikeInitialledName(value: String): Boolean {
        val tokens = value.trim().split(WHITESPACE)
        val initials = tokens.count { INITIAL.matches(it) }
        val words = tokens.filterNot { INITIAL.matches(it) }
        return initials == 1 && words.size in 1..2 &&
            words.all { word ->
                word.length > 2 && word.first().isUpperCase() && word.drop(1).all { it.isLowerCase() || it == '-' }
            }
    }

    private fun nameWords(value: String): List<String> = value
        .split(WHITESPACE)
        .filter { it.any(Char::isLetter) }
        .filterNot { it.length <= 2 }

    private val INITIAL = Regex("\\p{Lu}\\.")

    /**
     * An institution or company word as a whole word (`Gemeente Nieuwveld`,
     * `Acme S.A.`) or as the end of a compound (`Stadtverwaltung`,
     * `Finanzamt`). Markers never match inside a word, so `Agata` or `Barbara`
     * stay person names.
     */
    fun looksLikeInstitutionName(value: String): Boolean {
        val words = NamingTextKeys.dictionaryKey(value)
            .split(WHITESPACE)
            .map { word -> word.filter(Char::isLetterOrDigit) }
            .filter { it.isNotEmpty() }
        return words.any { word ->
            word in INSTITUTION_WORDS || INSTITUTION_COMPOUND_ENDINGS.any { word.length > it.length && word.endsWith(it) }
        } || words.windowed(2).any { (first, second) -> "$first$second" in INSTITUTION_WORDS }
    }

    private val WHITESPACE = Regex("\\s+")

    /** Whole words in [NamingTextKeys.dictionaryKey] form, punctuation removed (`s.a.` is `sa`). */
    private val INSTITUTION_WORDS = setOf(
        // Legal forms
        "gmbh", "ag", "kg", "ug", "ev", "inc", "ltd", "llc", "plc", "sa", "sp", "spzoo", "sl", "srl", "spa",
        "sarl", "sas", "lda", "bv", "nv",
        // Sector and trade words
        "bank", "banca", "banco", "banque", "bar", "cafe", "insurance", "assurance", "seguro", "seguros",
        "ubezpieczenie", "ubezpieczenia", "clinic", "klinika", "praxis", "med", "service", "services",
        "servicos", "servizi", "agentur", "marche", "taller", "energy", "energia", "energie", "media",
        "telecom", "group", "grupa", "gruppe", "company", "holding",
        // Public bodies and offices
        "council", "city", "county", "municipality", "authority", "office", "department", "agency",
        "urzad", "gmina", "miasta", "starostwo", "poczta", "biuro", "administracja", "zarzad",
        "nieruchomosci", "obslugi", "spoldzielnia", "wspolnota",
        "stadt", "gemeinde", "verwaltung", "finanzamt", "landratsamt", "kreis",
        "ayuntamiento", "agencia", "hacienda", "consejeria", "diputacion",
        "mairie", "prefecture", "caisse", "tresor",
        "comune", "agenzia", "regione", "provincia", "questura",
        "camara", "municipal", "junta", "freguesia", "autoridade", "tributaria",
        "gemeente", "belastingdienst", "provincie", "waterschap"
    )

    /** German compounds name their institution at the end: `Stadtverwaltung`, `Krankenkasse`. */
    private val INSTITUTION_COMPOUND_ENDINGS = setOf(
        "amt", "verwaltung", "werke", "kasse", "versicherung", "bank", "gericht", "behorde"
    )
}
