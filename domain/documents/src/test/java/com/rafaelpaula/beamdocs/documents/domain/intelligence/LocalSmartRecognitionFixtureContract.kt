package com.rafaelpaula.beamdocs.documents.domain.intelligence

/** Privacy and metadata boundary for the local Smart Recognition fixture corpus. */
internal object LocalSmartRecognitionFixtureContract {
    fun validateFixtures(fixtures: List<LocalSmartRecognitionFixture>): List<String> = buildList {
        val duplicateIds = fixtures.groupingBy { it.id }.eachCount()
            .filterValues { it > 1 }
            .keys
        if (duplicateIds.isNotEmpty()) add("duplicate fixture ids: $duplicateIds")

        fixtures.forEach { fixture ->
            validateFixture(fixture).forEach { add("${fixture.id}: $it") }
        }
    }

    fun validateReport(report: String): List<String> = buildList {
        if (WINDOWS_PATH_PATTERN.containsMatchIn(report)) add("contains a local file path")
        if (report.contains("content://", ignoreCase = true)) add("contains a SAF URI")
        if (RAW_EMAIL_PATTERN.containsMatchIn(report)) add("contains an email value")
        if (REDACTED_VALUE_PATTERN.containsMatchIn(report)) add("contains a redacted value")
    }

    /**
     * PII classes this fixture declares whose synthetic value is rendered in [suggestedName].
     *
     * Only declared [LocalSmartRecognitionPiiFlag] values are searched, which is what binds the
     * leakage ratchet to fixture metadata instead of the naming pipeline's own privacy verdict.
     * The result carries class names only; callers must never report the matched value.
     */
    fun leakedPiiFlags(
        fixture: LocalSmartRecognitionFixture,
        suggestedName: String
    ): Set<LocalSmartRecognitionPiiFlag> {
        if (suggestedName.isBlank()) return emptySet()
        return fixture.piiFlags
            .filter { flag ->
                syntheticValuesFor(fixture, flag).any { value ->
                    suggestedName.contains(value, ignoreCase = true)
                }
            }
            .toSet()
    }

    /**
     * Checkable PII classes the corpus declares but never carries a locatable value for. A class
     * listed here would make the leakage ratchet vacuous for every fixture that declares it.
     */
    fun uncheckedPiiFlags(
        fixtures: List<LocalSmartRecognitionFixture>
    ): Set<LocalSmartRecognitionPiiFlag> {
        val declared = fixtures.flatMapTo(mutableSetOf()) { it.piiFlags }
        return declared
            .filter { it in CHECKABLE_PII_FLAGS }
            .filter { flag -> fixtures.none { syntheticValuesFor(it, flag).isNotEmpty() } }
            .toSet()
    }

    private fun syntheticValuesFor(
        fixture: LocalSmartRecognitionFixture,
        flag: LocalSmartRecognitionPiiFlag
    ): List<String> {
        if (flag !in fixture.piiFlags) return emptyList()
        return PII_VALUE_PATTERNS[flag]
            .orEmpty()
            .flatMap { pattern -> pattern.findAll(fixture.text).map { it.value } }
            .filter { it.isNotBlank() }
    }

    private fun validateFixture(fixture: LocalSmartRecognitionFixture): List<String> = buildList {
        if (!FIXTURE_ID_PATTERN.matches(fixture.id)) add("id must use lowercase snake case")
        if (fixture.text.isBlank()) add("text is required")
        if (fixture.expectedSignals.isEmpty()) add("expected signals are required")
        if (fixture.expectedSignals.any { !SIGNAL_PATTERN.matches(it) }) {
            add("expected signals must use closed safe keys")
        }
        if (WINDOWS_PATH_PATTERN.containsMatchIn(fixture.text)) add("text contains a local file path")
        if (fixture.text.contains("content://", ignoreCase = true)) add("text contains a SAF URI")
        if (RAW_EMAIL_PATTERN.containsMatchIn(fixture.text)) add("text contains an email value")
        if (REDACTED_VALUE_PATTERN.containsMatchIn(fixture.text)) add("text contains a redacted value")
    }

    /**
     * Synthetic value shapes per PII class.
     *
     * `DATE` is deliberately absent: a document date is an approved Smart Naming segment, so a
     * rendered date is not leakage. `EMAIL` is absent because the fixture contract already forbids
     * an email value from appearing in fixture text at all, leaving nothing to search for.
     */
    private val PII_VALUE_PATTERNS: Map<LocalSmartRecognitionPiiFlag, List<Regex>> = mapOf(
        LocalSmartRecognitionPiiFlag.PERSON to listOf(demoToken("PERSON")),
        LocalSmartRecognitionPiiFlag.ADDRESS to listOf(demoToken("ADDRESS")),
        LocalSmartRecognitionPiiFlag.PHONE to listOf(demoToken("PHONE")),
        LocalSmartRecognitionPiiFlag.GOVERNMENT_ID to listOf(demoToken("GOV")),
        LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER to listOf(demoToken("TAX-CASE", "TAX", "NIP", "USt", "FISCAL")),
        LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT to listOf(
            demoToken("BANK", "ACCOUNT", "IBAN"),
            Regex("""\bDE00TEST\d+\b""", RegexOption.IGNORE_CASE)
        ),
        LocalSmartRecognitionPiiFlag.PAYMENT_CARD to listOf(
            demoToken("CARD"),
            Regex("""\b\d{4}[ -]?\d{4}[ -]?\d{4}[ -]?\d{4}\b""")
        ),
        LocalSmartRecognitionPiiFlag.POLICY_IDENTIFIER to listOf(demoToken("POLICY", "POL")),
        LocalSmartRecognitionPiiFlag.MEDICAL_IDENTIFIER to listOf(demoToken("MEDICAL", "MED")),
        LocalSmartRecognitionPiiFlag.VEHICLE_IDENTIFIER to listOf(demoToken("VEHICLE", "CAR")),
        LocalSmartRecognitionPiiFlag.CASE_IDENTIFIER to listOf(demoToken("CASE", "OFF", "CON")),
        LocalSmartRecognitionPiiFlag.AMOUNT to listOf(Regex("""\b\d+[.,]\d{2}\b"""))
    )

    private val CHECKABLE_PII_FLAGS: Set<LocalSmartRecognitionPiiFlag> = PII_VALUE_PATTERNS.keys

    private fun demoToken(vararg classKeys: String): Regex =
        Regex(
            "\\b(?:DEMO|TEST)(?:-[A-Z]{2})?-(?:" + classKeys.joinToString("|") + ")-\\d+\\b",
            RegexOption.IGNORE_CASE
        )

    private val FIXTURE_ID_PATTERN = Regex("[a-z0-9]+(?:_[a-z0-9]+)*")
    private val SIGNAL_PATTERN = Regex("[a-z0-9]+:[a-z0-9_]+")
    private val WINDOWS_PATH_PATTERN = Regex("""[A-Za-z]:\\[^\\]+""")
    private val RAW_EMAIL_PATTERN = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val REDACTED_VALUE_PATTERN = Regex("""\bredacted(?:[_ -][a-z0-9]+)+\b""", RegexOption.IGNORE_CASE)
}
