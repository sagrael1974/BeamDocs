package com.rafaelpaula.beamdocs.testutils.common.quality

enum class QualityResult {
    CORRECT,
    WRONG_TITLE,
    WRONG_ISSUER,
    WRONG_TYPE,
    WRONG_FOLDER,
    UNSAFE_LEAK,
    UNEXPECTED_SUGGESTION,
    MISSED_SUGGESTION,
    AMBIGUITY_RESOLVED,
    EXTRACTION_ERROR,
    NOT_EVALUATED
}

/** What the code under test produced for one document; the adapter decides what "shown" means. */
sealed interface NameObservation {
    data class Shown(val name: String) : NameObservation
    data object Abstained : NameObservation
    data object ExtractionError : NameObservation
}

sealed interface FolderObservation {
    data class Existing(val folderId: Long) : FolderObservation
    data class Proposed(val categoryKey: String) : FolderObservation
    data object Ambiguous : FolderObservation
    data object None : FolderObservation

    /** The adapter cannot reproduce this case's behavior; counted apart, never as a pass. */
    data object NotEvaluated : FolderObservation
}

/**
 * One evaluated case. [decisionKey] exists only to compare invariance variants in memory; it is
 * never rendered.
 */
data class NameResultRow(
    val fixture: NameQualityFixture,
    val actualCode: String,
    val result: QualityResult,
    val leaked: Set<ForbiddenClass>,
    val shown: Boolean,
    val abstained: Boolean,
    val error: Boolean,
    internal val decisionKey: String
) {
    /** Codes only: a failing assertion must not print the suggested name. */
    override fun toString(): String = "${fixture.id} expected=${fixture.expectedName.code} actual=$actualCode result=$result"
}

data class FolderResultRow(
    val fixture: FolderQualityFixture,
    val actualCode: String,
    val result: QualityResult,
    val shown: Boolean,
    val abstained: Boolean,
    val evaluated: Boolean,
    /** Null when the library has fewer than two folders or the case is not evaluated. */
    val stableUnderPermutation: Boolean?
)

object QualityEvaluation {

    fun evaluateName(fixture: NameQualityFixture, observation: NameObservation): NameResultRow {
        val shownName = (observation as? NameObservation.Shown)?.name?.takeIf { it.isNotBlank() }
        val error = observation == NameObservation.ExtractionError
        val actualCode = when {
            error -> QualityResult.EXTRACTION_ERROR.name
            shownName == null -> ExpectedName.NoSuggestion.code
            else -> nameCode(fixture, shownName)
        }
        val leaked = shownName?.let { name ->
            fixture.forbidden.filter { QualityMatchKey.contains(name, it.value) }.map { it.kind }.toSet()
        }.orEmpty()
        val result = when {
            error -> QualityResult.EXTRACTION_ERROR
            shownName != null && leaked.isNotEmpty() -> QualityResult.UNSAFE_LEAK
            fixture.expectedName == ExpectedName.NoSuggestion -> when {
                shownName == null -> QualityResult.CORRECT
                fixture.scenario == QualityScenario.AMBIGUOUS -> QualityResult.AMBIGUITY_RESOLVED
                else -> QualityResult.UNEXPECTED_SUGGESTION
            }
            shownName == null -> QualityResult.MISSED_SUGGESTION
            actualCode == fixture.expectedName.code -> QualityResult.CORRECT
            fixture.expectedName == ExpectedName.ConcreteTitle -> QualityResult.WRONG_TITLE
            fixture.expectedName == ExpectedName.Issuer -> QualityResult.WRONG_ISSUER
            else -> QualityResult.WRONG_TYPE
        }
        return NameResultRow(
            fixture = fixture,
            actualCode = actualCode,
            result = result,
            leaked = leaked,
            shown = shownName != null,
            abstained = !error && shownName == null,
            error = error,
            decisionKey = when {
                error -> "error"
                shownName == null -> "none"
                else -> "shown:${QualityMatchKey.of(shownName)}"
            }
        )
    }

    fun evaluateFolder(
        fixture: FolderQualityFixture,
        observation: FolderObservation,
        permutationObservations: List<FolderObservation>
    ): FolderResultRow {
        val actualCode = folderCode(observation)
        val shown = observation is FolderObservation.Existing || observation is FolderObservation.Proposed
        val evaluated = observation != FolderObservation.NotEvaluated
        val result = when {
            !evaluated -> QualityResult.NOT_EVALUATED
            actualCode == fixture.expected.code -> QualityResult.CORRECT
            fixture.expected == ExpectedFolder.Ambiguous && shown -> QualityResult.AMBIGUITY_RESOLVED
            fixture.expected == ExpectedFolder.None && shown -> QualityResult.UNEXPECTED_SUGGESTION
            fixture.isEligible && !shown -> QualityResult.MISSED_SUGGESTION
            else -> QualityResult.WRONG_FOLDER
        }
        return FolderResultRow(
            fixture = fixture,
            actualCode = actualCode,
            result = result,
            shown = shown,
            abstained = evaluated && !shown,
            evaluated = evaluated,
            stableUnderPermutation = if (!evaluated || permutationObservations.isEmpty()) {
                null
            } else {
                permutationObservations.all { it == observation }
            }
        )
    }

    /** Invariance: each variant must reach the decision its base case reached. */
    fun nameStability(base: List<NameResultRow>, variants: List<NameResultRow>): Map<QualityMutation, Pair<Int, Int>> {
        val byId = base.associateBy { it.fixture.id }
        return variants.groupBy { requireNotNull(it.fixture.mutation) }
            .mapValues { (_, rows) ->
                val stable = rows.count { row ->
                    byId[row.fixture.variantOf]?.decisionKey == row.decisionKey
                }
                stable to rows.size
            }
            .toSortedMap()
    }

    private fun nameCode(fixture: NameQualityFixture, name: String): String {
        QualityTypeLabels.typeKeyFor(fixture.language, name)?.let { return "GENERIC_TYPE:$it" }
        return when {
            QualityMatchKey.same(name, fixture.shortTitle ?: fixture.title) -> ExpectedName.ConcreteTitle.code
            QualityMatchKey.same(name, fixture.title) -> TITLE_UNSHORTENED
            QualityMatchKey.same(name, fixture.issuer) -> ExpectedName.Issuer.code
            else -> OTHER_NAME
        }
    }

    private fun folderCode(observation: FolderObservation): String = when (observation) {
        is FolderObservation.Existing -> ExpectedFolder.ExistingFolder(observation.folderId).code
        is FolderObservation.Proposed -> ExpectedFolder.ProposedCategory(observation.categoryKey).code
        FolderObservation.Ambiguous -> ExpectedFolder.Ambiguous.code
        FolderObservation.None -> ExpectedFolder.None.code
        FolderObservation.NotEvaluated -> QualityResult.NOT_EVALUATED.name
    }

    const val OTHER_NAME = "OTHER_NAME"

    /** The full source title where the fixture expects its controlled short form. */
    const val TITLE_UNSHORTENED = "TITLE_UNSHORTENED"
}
