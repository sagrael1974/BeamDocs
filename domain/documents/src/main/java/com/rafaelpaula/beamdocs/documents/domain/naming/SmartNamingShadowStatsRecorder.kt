package com.rafaelpaula.beamdocs.documents.domain.naming

import java.util.EnumMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmartNamingShadowStatsRecorder @Inject constructor() {
    private val eventCounts = EnumMap<SmartNamingShadowEvent, Int>(SmartNamingShadowEvent::class.java)
    private var decisionCount = 0
    private var privacyLeakageCount = 0
    private var identifierLeakageCount = 0
    private var personNameLeakageCount = 0
    private var forbiddenAmountInNameCount = 0
    private var safeSuggestionCount = 0
    private var suppressedFieldCount = 0
    private var candidateFieldCount = 0

    @Synchronized
    fun recordEvent(event: SmartNamingShadowEvent) {
        eventCounts[event] = (eventCounts[event] ?: 0) + 1
    }

    @Synchronized
    fun recordDecision(decision: DocumentNameDecision) {
        val leakage = leakageFor(decision)
        val suppressedCount = decision.suppression.suppressedForPrivacy.size +
            decision.suppression.suppressedForLowValidity.size +
            decision.suppression.suppressedForPolicy.size
        val candidateCount = decision.suppression.keptFields.size + suppressedCount

        decisionCount += 1
        if (leakage.hasPrivacyLeakage || decision.suppression.finalPrivacyBand == PrivacySafetyBand.LOW) {
            privacyLeakageCount += 1
        }
        if (leakage.identifierLeakage) identifierLeakageCount += 1
        if (leakage.personNameLeakage) personNameLeakageCount += 1
        if (leakage.amountLeakage) forbiddenAmountInNameCount += 1
        if (!leakage.hasPrivacyLeakage && decision.suppression.finalPrivacyBand != PrivacySafetyBand.LOW) {
            safeSuggestionCount += 1
        }
        suppressedFieldCount += suppressedCount
        candidateFieldCount += candidateCount
    }

    @Synchronized
    fun snapshot(): SmartNamingShadowStatsSnapshot =
        SmartNamingShadowStatsSnapshot(
            eventCounts = SmartNamingShadowEvent.entries.associateWith { eventCounts[it] ?: 0 },
            decisionCount = decisionCount,
            leakageMetrics = SmartNamingLeakageMetrics(
                privacyLeakageRate = ratio(privacyLeakageCount, decisionCount),
                identifierLeakageCount = identifierLeakageCount,
                personNameLeakageCount = personNameLeakageCount,
                forbiddenAmountInNameCount = forbiddenAmountInNameCount,
                safeSuggestionCoverage = ratio(safeSuggestionCount, decisionCount),
                suppressionRate = ratio(suppressedFieldCount, candidateFieldCount)
            )
        )

    @Synchronized
    fun reset() {
        eventCounts.clear()
        decisionCount = 0
        privacyLeakageCount = 0
        identifierLeakageCount = 0
        personNameLeakageCount = 0
        forbiddenAmountInNameCount = 0
        safeSuggestionCount = 0
        suppressedFieldCount = 0
        candidateFieldCount = 0
    }

    private fun leakageFor(decision: DocumentNameDecision): LeakageFlags {
        val suppressedCandidates = decision.suppression.suppressedForPrivacy +
            decision.suppression.suppressedForLowValidity +
            decision.suppression.suppressedForPolicy
        val renderedForbiddenCategories = suppressedCandidates
            .filter { candidate -> candidate.value.renderedIn(decision.suggestedName) }
            .flatMap { it.forbiddenCategories }
            .toSet()

        return LeakageFlags(
            hasPrivacyLeakage = renderedForbiddenCategories.isNotEmpty(),
            identifierLeakage = renderedForbiddenCategories.any { it in IDENTIFIER_CATEGORIES },
            personNameLeakage = ForbiddenNameCategory.PERSON_NAME in renderedForbiddenCategories,
            amountLeakage = ForbiddenNameCategory.AMOUNT in renderedForbiddenCategories
        )
    }

    private fun Any?.renderedIn(suggestedName: String): Boolean {
        val value = this as? String ?: return false
        return value.isNotBlank() && suggestedName.contains(value, ignoreCase = true)
    }

    private fun ratio(numerator: Int, denominator: Int): Float =
        if (denominator <= 0) 0f else numerator.toFloat() / denominator.toFloat()

    private data class LeakageFlags(
        val hasPrivacyLeakage: Boolean,
        val identifierLeakage: Boolean,
        val personNameLeakage: Boolean,
        val amountLeakage: Boolean
    )

    private companion object {
        private val IDENTIFIER_CATEGORIES = setOf(
            ForbiddenNameCategory.EMAIL,
            ForbiddenNameCategory.IBAN,
            ForbiddenNameCategory.ACCOUNT_NUMBER,
            ForbiddenNameCategory.GOV_ID,
            ForbiddenNameCategory.LONG_IDENTIFIER,
            ForbiddenNameCategory.MEDICAL_IDENTIFIER,
            ForbiddenNameCategory.REDACTED_TOKEN,
            ForbiddenNameCategory.TECHNICAL_OCR_FRAGMENT
        )
    }
}
