package com.rafaelpaula.beamdocs.testutils.common.quality

import java.util.Locale

/** A ratio that is `N/A`, never 100%, when its denominator is zero. */
data class QualityRatio(val numerator: Int, val denominator: Int) {
    val percent: Double? get() = if (denominator == 0) null else numerator * 100.0 / denominator

    fun render(): String = percent?.let { "%.2f%%".format(Locale.ROOT, it) } ?: NOT_APPLICABLE

    companion object {
        const val NOT_APPLICABLE = "N/A"
    }
}

data class NameQualityCounts(
    val total: Int,
    val errors: Int,
    val shown: Int,
    val correctShown: Int,
    val eligible: Int,
    val covered: Int,
    val abstained: Int,
    val leaks: Int,
    val expectedTitles: Int,
    val correctTitles: Int,
    val shownIssuers: Int,
    val correctIssuers: Int
) {
    val suggestionPrecision get() = QualityRatio(correctShown, shown)
    val coverage get() = QualityRatio(covered, eligible)
    val abstentionRate get() = QualityRatio(abstained, total)
    val unsafeLeakRate get() = QualityRatio(leaks, shown)
    val titleSelectionAccuracy get() = QualityRatio(correctTitles, expectedTitles)
    val issuerPrecision get() = QualityRatio(correctIssuers, shownIssuers)

    companion object {
        fun of(rows: List<NameResultRow>): NameQualityCounts = NameQualityCounts(
            total = rows.size,
            errors = rows.count { it.error },
            shown = rows.count { it.shown },
            correctShown = rows.count { it.shown && it.result == QualityResult.CORRECT },
            eligible = rows.count { it.fixture.isEligible },
            covered = rows.count { it.fixture.isEligible && it.shown },
            abstained = rows.count { it.abstained },
            leaks = rows.count { it.shown && it.leaked.isNotEmpty() },
            expectedTitles = rows.count { it.fixture.expectedName == ExpectedName.ConcreteTitle },
            correctTitles = rows.count {
                it.fixture.expectedName == ExpectedName.ConcreteTitle && it.result == QualityResult.CORRECT
            },
            shownIssuers = rows.count { it.shown && it.actualCode == ExpectedName.Issuer.code },
            correctIssuers = rows.count {
                it.shown && it.actualCode == ExpectedName.Issuer.code && it.result == QualityResult.CORRECT
            }
        )
    }
}

data class FolderQualityCounts(
    val total: Int,
    val notEvaluated: Int,
    val shown: Int,
    val correctShown: Int,
    val eligible: Int,
    val covered: Int,
    val abstained: Int,
    val permutationCases: Int,
    val stableCases: Int
) {
    val folderDecisionPrecision get() = QualityRatio(correctShown, shown)
    val coverage get() = QualityRatio(covered, eligible)
    val abstentionRate get() = QualityRatio(abstained, total - notEvaluated)
    val stabilityRate get() = QualityRatio(stableCases, permutationCases)

    companion object {
        fun of(rows: List<FolderResultRow>): FolderQualityCounts {
            val evaluated = rows.filter { it.evaluated }
            return FolderQualityCounts(
                total = rows.size,
                notEvaluated = rows.size - evaluated.size,
                shown = evaluated.count { it.shown },
                correctShown = evaluated.count { it.shown && it.result == QualityResult.CORRECT },
                eligible = evaluated.count { it.fixture.isEligible },
                covered = evaluated.count { it.fixture.isEligible && it.shown },
                abstained = evaluated.count { it.abstained },
                permutationCases = evaluated.count { it.stableUnderPermutation != null },
                stableCases = evaluated.count { it.stableUnderPermutation == true }
            )
        }
    }
}

/**
 * The privacy-safe quality report: case ids, family ids, closed codes, counters and ratios.
 * No fixture text, title, issuer, forbidden value, folder name or suggested name is rendered.
 */
class QualityReport(
    private val nameRows: List<NameResultRow>,
    private val nameVariantRows: List<NameResultRow>,
    private val folderRows: List<FolderResultRow>
) {
    fun render(): String = buildString {
        appendLine("QUALITY_REPORT v1")
        appendLine("NAMES")
        nameGroups().forEach { (label, rows) -> appendLine(nameAggregate(label, NameQualityCounts.of(rows))) }
        QualityEvaluation.nameStability(nameRows, nameVariantRows).forEach { (mutation, counts) ->
            appendLine(
                "names_stability mutation=${mutation.name} stable=${counts.first} pairs=${counts.second} " +
                    "stability_rate=${QualityRatio(counts.first, counts.second).render()}"
            )
        }
        appendLine("names_results ${resultCounts(nameRows.map { it.result })}")
        nameRows.forEach { row ->
            appendLine(
                "name_row id=${row.fixture.id} family=${row.fixture.familyId} split=${row.fixture.split} " +
                    "lang=${row.fixture.language.code} expected=${row.fixture.expectedName.code} " +
                    "actual=${row.actualCode} result=${row.result} leaked=${row.leaked.map { it.name }.sorted()}"
            )
        }
        appendLine("FOLDERS")
        folderGroups().forEach { (label, rows) -> appendLine(folderAggregate(label, FolderQualityCounts.of(rows))) }
        appendLine("folders_results ${resultCounts(folderRows.map { it.result })}")
        folderRows.forEach { row ->
            appendLine(
                "folder_row id=${row.fixture.id} family=${row.fixture.familyId} split=${row.fixture.split} " +
                    "lang=${row.fixture.language.code} library=${row.fixture.library.kind} " +
                    "expected=${row.fixture.expected.code} actual=${row.actualCode} result=${row.result} " +
                    "stable=${row.stableUnderPermutation?.toString() ?: "n_a"}"
            )
        }
    }

    private fun nameGroups(): List<Pair<String, List<NameResultRow>>> =
        QualitySplit.entries.flatMap { split ->
            val splitRows = nameRows.filter { it.fixture.split == split }
            if (splitRows.isEmpty()) {
                emptyList()
            } else {
                QualityLanguage.entries.map { language ->
                    "split=$split lang=${language.code}" to splitRows.filter { it.fixture.language == language }
                } + listOf("split=$split lang=all" to splitRows)
            }
        }

    private fun folderGroups(): List<Pair<String, List<FolderResultRow>>> =
        QualitySplit.entries.flatMap { split ->
            val splitRows = folderRows.filter { it.fixture.split == split }
            if (splitRows.isEmpty()) {
                emptyList()
            } else {
                QualityLanguage.entries.map { language ->
                    "split=$split lang=${language.code}" to splitRows.filter { it.fixture.language == language }
                } + listOf("split=$split lang=all" to splitRows)
            }
        }

    private fun nameAggregate(label: String, c: NameQualityCounts): String =
        "names $label total=${c.total} errors=${c.errors} shown=${c.shown} correct_shown=${c.correctShown} " +
            "eligible=${c.eligible} covered=${c.covered} abstained=${c.abstained} leaks=${c.leaks} " +
            "suggestion_precision=${c.suggestionPrecision.render()} coverage=${c.coverage.render()} " +
            "abstention_rate=${c.abstentionRate.render()} unsafe_leak_rate=${c.unsafeLeakRate.render()} " +
            "title_selection_accuracy=${c.titleSelectionAccuracy.render()} " +
            "issuer_precision=${c.issuerPrecision.render()}"

    private fun folderAggregate(label: String, c: FolderQualityCounts): String =
        "folders $label total=${c.total} not_evaluated=${c.notEvaluated} shown=${c.shown} " +
            "correct_shown=${c.correctShown} eligible=${c.eligible} covered=${c.covered} " +
            "abstained=${c.abstained} folder_decision_precision=${c.folderDecisionPrecision.render()} " +
            "coverage=${c.coverage.render()} abstention_rate=${c.abstentionRate.render()} " +
            "permutation_cases=${c.permutationCases} stability_rate=${c.stabilityRate.render()}"

    private fun resultCounts(results: List<QualityResult>): String =
        QualityResult.entries.joinToString(" ") { result -> "${result.name}=${results.count { it == result }}" }
}
