package com.rafaelpaula.beamdocs.testutils.common.quality

/** Structural checks on the quality corpus and its report; each returns violations, empty = pass. */
object QualityCorpusGuards {

    private val reportSeparators = Regex("[\\s|=:,\\[\\]]+")
    private val allowedAtoms = listOf(
        Regex("[a-z0-9_]+"),
        Regex("[A-Z0-9_]+"),
        Regex("\\d+(\\.\\d+)?%"),
        Regex(Regex.escape(QualityRatio.NOT_APPLICABLE))
    )

    /** A family id (template) may live in only one split, so translations never cross it. */
    fun familySplitViolations(fixtures: List<NameQualityFixture>): List<String> =
        fixtures.groupBy { it.familyId }
            .filterValues { rows -> rows.map { it.split }.toSet().size > 1 }
            .keys.sorted()
            .map { "family $it spans several splits" }

    fun duplicateIds(ids: List<String>): List<String> =
        ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.sorted().map { "duplicate id $it" }

    /** Contract scenarios missing per language. */
    fun missingContractScenarios(fixtures: List<NameQualityFixture>): List<String> =
        QualityLanguage.entries.flatMap { language ->
            val covered = fixtures
                .filter { it.split == QualitySplit.CONTRACT && it.language == language }
                .mapNotNull { it.scenario }
                .toSet()
            (QualityScenario.entries - covered).map { "${language.code} misses contract scenario $it" }
        }

    /**
     * Declared values must occur in the fixture text, otherwise the matching expectation or the
     * leak check would be vacuous; the expected field must be declared.
     */
    fun declarationViolations(fixtures: List<NameQualityFixture>): List<String> = fixtures.flatMap { f ->
        buildList {
            if (f.typeKey !in QualityTypeLabels.typeKeys) add("${f.id}: unknown type key")
            val expected = f.expectedName
            if (expected is ExpectedName.GenericType && expected.typeKey !in QualityTypeLabels.typeKeys) {
                add("${f.id}: unknown generic type")
            }
            if (expected == ExpectedName.ConcreteTitle && f.title == null && f.shortTitle == null) {
                add("${f.id}: expected title missing")
            }
            if (expected == ExpectedName.Issuer && f.issuer == null) add("${f.id}: expected issuer missing")
            listOfNotNull(f.title, f.issuer).forEach { value ->
                if (!QualityMatchKey.contains(f.text, value)) add("${f.id}: declared value absent from text")
            }
            f.forbidden.forEach { forbidden ->
                if (!QualityMatchKey.contains(f.text, forbidden.value)) {
                    add("${f.id}: forbidden ${forbidden.kind} absent from text")
                }
            }
        }
    }

    fun folderDeclarationViolations(fixtures: List<FolderQualityFixture>): List<String> = fixtures.flatMap { f ->
        val ids = f.library.folders.map { it.id }
        buildList {
            if (ids.toSet().size != ids.size) add("${f.id}: duplicate folder id")
            val expected = f.expected
            if (expected is ExpectedFolder.ExistingFolder && expected.folderId !in ids) {
                add("${f.id}: expected folder not in library")
            }
            f.library.categoryPreference.values.forEach { if (it !in ids) add("${f.id}: preference outside library") }
            val memory = f.library.memory
            if (memory is QualityMemoryState.MissingTarget && memory.folderId in ids) {
                add("${f.id}: missing target exists")
            }
        }
    }

    /**
     * Report lines may hold only closed codes, ids, counters and ratios. Any atom outside that
     * grammar, or any declared fixture value, is a leak.
     */
    fun reportViolations(
        report: String,
        nameFixtures: List<NameQualityFixture>,
        folderFixtures: List<FolderQualityFixture>
    ): List<String> {
        val grammar = report.lines().withIndex().flatMap { (index, line) ->
            line.split(reportSeparators)
                .filter { it.isNotEmpty() }
                .filterNot { atom -> allowedAtoms.any { it.matches(atom) } }
                .map { "line ${index + 1}: atom outside the report grammar" }
        }
        val values = fragments(nameFixtures, folderFixtures)
            .filter { QualityMatchKey.contains(report, it) }
            .map { "report contains a declared fixture value" }
        return grammar + values.distinct()
    }

    private fun fragments(
        nameFixtures: List<NameQualityFixture>,
        folderFixtures: List<FolderQualityFixture>
    ): Set<String> {
        val closedWords = buildSet {
            QualityScenario.entries.forEach { add(it.name.lowercase()) }
            QualityTypeLabels.typeKeys.forEach { add(it.lowercase()) }
            QualityLanguage.entries.forEach { add(it.code) }
            folderFixtures.forEach { add(it.categoryKey) }
        }
        val values = nameFixtures.flatMap { f ->
            listOfNotNull(f.title, f.shortTitle, f.issuer) + f.forbidden.map { it.value } + f.text.lines()
        } + folderFixtures.flatMap { f -> f.library.folders.map { it.name } }
        return values
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { QualityMatchKey.of(it) in closedWords }
            .toSet()
    }
}
