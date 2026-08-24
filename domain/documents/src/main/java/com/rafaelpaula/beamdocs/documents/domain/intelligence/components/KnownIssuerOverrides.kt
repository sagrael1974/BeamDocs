package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import java.text.Normalizer
import java.util.Locale

/**
 * Bounded, data-only issuer overrides.
 *
 * General header rules own issuer extraction. An override exists only where a general rule
 * cannot recover the canonical institution name, in practice because OCR mangles the name
 * itself and the document carries no other usable header.
 *
 * The contract is enforced here and re-checked by `KnownIssuerOverridesTest`:
 *  - an override is data in [overrides], never a branch in extraction code;
 *  - at most [MAX_PER_CATEGORY] overrides per [Category] and [MAX_TOTAL] overall;
 *  - every override is proven by exactly one fixture, addressed by [Override.id];
 *  - an override never carries a person name, address, or any other personal value.
 */
internal object KnownIssuerOverrides {

    private const val MIN_COMPACT_TOKEN_LENGTH = 4
    private val NON_ALPHANUMERIC = Regex("[^a-z0-9]")
    private val OVERRIDE_ID_PATTERN = Regex("[a-z0-9]+(?:_[a-z0-9]+)*")

    const val MAX_PER_CATEGORY = 3
    const val MAX_TOTAL = 15

    /** Category budget owner. Not a document type: it only bounds how many overrides may exist. */
    enum class Category {
        BANK,
        INSURANCE,
        OFFICIAL_LETTER,
        CAR,
        HOUSING,
        WORK
    }

    /**
     * One override.
     *
     * Matching runs against [com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText.matchingReady],
     * so every token must already be normalized (lowercase, diacritics folded).
     *
     * @param anyOfTokens matches when the normalized text contains any of these.
     * @param anyOfPrefixes matches when the normalized text starts with any of these; this is how
     *   an OCR-truncated leading character is tolerated.
     * @param allOfPatterns additional constraint; when present, every pattern must match. Used for
     *   institutions whose name survives OCR only as a set of mangled fragments.
     */
    data class Override(
        val id: String,
        val category: Category,
        val canonicalName: String,
        val anyOfTokens: List<String> = emptyList(),
        val anyOfPrefixes: List<String> = emptyList(),
        val allOfPatterns: List<Regex> = emptyList()
    ) {
        fun matches(matchingReady: String): Boolean {
            val hasSelector = anyOfTokens.isNotEmpty() || anyOfPrefixes.isNotEmpty()
            val selected = !hasSelector ||
                anyOfTokens.any { matchingReady.contains(it) } ||
                anyOfPrefixes.any { matchingReady.startsWith(it) }

            return selected && allOfPatterns.all { it.containsMatchIn(matchingReady) }
        }
    }

    val overrides: List<Override> = listOf(
        Override(
            id = "bank_bnp_paribas",
            category = Category.BANK,
            canonicalName = "BNP PARIBAS",
            anyOfTokens = listOf("bnp paribas")
        ),
        Override(
            id = "bank_ing",
            category = Category.BANK,
            canonicalName = "ING",
            anyOfTokens = listOf("ing-diba", "ing-dibo", "ing-diro", "ing-di8o", " ing "),
            anyOfPrefixes = listOf("ing ")
        ),
        Override(
            id = "insurance_interrisk",
            category = Category.INSURANCE,
            canonicalName = "InterRisk",
            anyOfTokens = listOf("interrisk")
        ),
        Override(
            id = "official_poczta_polska",
            category = Category.OFFICIAL_LETTER,
            canonicalName = "Poczta Polska",
            anyOfTokens = listOf("poczta polska")
        ),
        Override(
            id = "official_big_infomonitor",
            category = Category.OFFICIAL_LETTER,
            canonicalName = "BIG InfoMonitor",
            anyOfTokens = listOf("big infomonitor")
        ),
        Override(
            id = "official_agentur_fuer_arbeit",
            category = Category.OFFICIAL_LETTER,
            canonicalName = "Agentur fur Arbeit",
            anyOfTokens = listOf("agentur fur arbeit", "agentur fuer arbeit")
        ),
        Override(
            id = "car_zentrale_bussgeldstelle",
            category = Category.CAR,
            canonicalName = "Zentrale Bussgeldstelle",
            anyOfTokens = listOf("zentrale bussgeldstelle", "zentrale bußgeldstelle")
        ),
        Override(
            id = "car_parkraum_service",
            category = Category.CAR,
            canonicalName = "Parkraum Service",
            anyOfTokens = listOf("parkraum service")
        ),
        Override(
            id = "car_zarzad_komunikacji_miejskiej",
            category = Category.CAR,
            canonicalName = "Zarzad Komunikacji Miejskiej",
            anyOfTokens = listOf("zarzad komunikacji miejskiej")
        ),
        Override(
            id = "housing_administracja_domow_miejskich",
            category = Category.HOUSING,
            canonicalName = "Administracja Domow Miejskich",
            anyOfTokens = listOf("administracja domow miejskich")
        ),
        Override(
            id = "housing_zarzad_budynkow_komunalnych",
            category = Category.HOUSING,
            canonicalName = "Zarzad Budynkow Komunalnych",
            anyOfTokens = listOf("zarzad budynkow komunalnych")
        ),
        // Fuzzy fallback: must stay after the exact housing entries above.
        Override(
            id = "housing_administracja_domow_mieszkalnych",
            category = Category.HOUSING,
            canonicalName = "Administracja Domow Mieszkalnych",
            allOfPatterns = listOf(
                Regex("\\b(?:a?d?ministrac\\w*|aministrac\\w*)\\b"),
                Regex("\\b(?:domow|donmow|domn?ow)\\b"),
                Regex("\\b(?:miesz\\w*|miesk\\w*|miok\\w*|mio?kal\\w*)\\b")
            )
        ),
        Override(
            id = "work_intaxo",
            category = Category.WORK,
            canonicalName = "Intaxo",
            anyOfTokens = listOf("intaxo"),
            anyOfPrefixes = listOf("ntaxo ")
        )
    )

    /** Compacted alphanumeric forms of every override token, used to exempt them from code-shape noise rules. */
    val compactedTokens: Set<String> = overrides
        .flatMap { it.anyOfTokens + it.anyOfPrefixes }
        .map { it.replace(NON_ALPHANUMERIC, "") }
        .filter { it.length >= MIN_COMPACT_TOKEN_LENGTH }
        .toSet()

    init {
        val violations = validate()
        require(violations.isEmpty()) { "Invalid known issuer overrides: $violations" }
    }

    /** Contract check, shared with the test so a violation reads the same way in both places. */
    fun validate(): List<String> = buildList {
        if (overrides.size > MAX_TOTAL) {
            add("global budget exceeded: ${overrides.size} > $MAX_TOTAL")
        }
        overrides.groupingBy { it.category }.eachCount()
            .filterValues { it > MAX_PER_CATEGORY }
            .forEach { (category, count) -> add("category budget exceeded: $category has $count") }
        overrides.groupingBy { it.id }.eachCount()
            .filterValues { it > 1 }
            .keys
            .forEach { add("duplicate override id: $it") }

        overrides.forEach { override ->
            if (!OVERRIDE_ID_PATTERN.matches(override.id)) add("${override.id}: id must use lowercase snake case")
            if (override.canonicalName.isBlank()) add("${override.id}: canonical name is required")
            if (override.anyOfTokens.isEmpty() &&
                override.anyOfPrefixes.isEmpty() &&
                override.allOfPatterns.isEmpty()
            ) {
                add("${override.id}: needs at least one matcher")
            }
            (override.anyOfTokens + override.anyOfPrefixes).forEach { token ->
                if (token.isBlank()) add("${override.id}: blank matcher token")
                if (token != token.lowercase()) add("${override.id}: matcher token must be lowercase")
            }
        }
    }

    fun resolve(matchingReady: String): Override? = overrides.firstOrNull { it.matches(matchingReady) }

    /** Reuses the bounded bank-alias catalog outside OCR extraction. */
    fun canonicalizeBankIssuer(value: String): String? =
        overrides
            .asSequence()
            .filter { it.category == Category.BANK }
            .firstOrNull { it.matches(value.toMatchingReady()) }
            ?.canonicalName

    private fun String.toMatchingReady(): String =
        Normalizer.normalize(this.replace("ł", "l").replace("Ł", "l"), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .trim()
}
