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

    private val FIXTURE_ID_PATTERN = Regex("[a-z0-9]+(?:_[a-z0-9]+)*")
    private val SIGNAL_PATTERN = Regex("[a-z0-9]+:[a-z0-9_]+")
    private val WINDOWS_PATH_PATTERN = Regex("""[A-Za-z]:\\[^\\]+""")
    private val RAW_EMAIL_PATTERN = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val REDACTED_VALUE_PATTERN = Regex("""\bredacted(?:[_ -][a-z0-9]+)+\b""", RegexOption.IGNORE_CASE)
}
