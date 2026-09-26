package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import java.security.MessageDigest

/**
 * Shared Smart suggestion trust contract for Detail and PostScan surfaces.
 *
 * A surface never treats a medium-confidence suggestion as fact:
 * high confidence may be [SmartActionAvailability.Applyable], medium confidence
 * is capped at [SmartActionAvailability.ReviewOnly], and every visible field
 * the user already ignored (same [SmartSuggestionFingerprint]) stays hidden.
 */
enum class SmartActionAvailability {
    /** No value or no grounds to show anything. */
    Hidden,

    /** May be shown as metadata only – no CTA. */
    ContextOnly,

    /** User may enter review/edit; no one-tap apply on this surface. */
    ReviewOnly,

    /** May be applied directly from this surface via a visible CTA. */
    Applyable
}

enum class SmartPolicyReason {
    NoValue,
    OcrNotReady,
    MatchesCurrentValue,
    AlreadyFiled,
    PreviouslyIgnored,
    PreviouslyAccepted,
    ConfidenceTooLow,
    MediumConfidence,
    HighConfidence,
    ContextMetadata
}

enum class SmartConfidenceBand {
    HIGH,
    MEDIUM,
    NONE;

    companion object {
        fun fromAnalysisConfidence(confidence: Float?): SmartConfidenceBand = when {
            RecognitionThresholds.isDetected(confidence) -> HIGH
            RecognitionThresholds.isVisible(confidence) -> MEDIUM
            else -> NONE
        }
    }
}

enum class SmartSuggestionField {
    NAME,
    FOLDER,
    CATEGORY
}

/**
 * Identity of one concrete suggestion as the user saw it.
 *
 * Deliberately excludes the document id – the same suggestion re-derived for
 * the same document must produce the same fingerprint. Storage scoping by
 * document happens in the ViewModel/repository layer.
 */
data class SmartSuggestionFingerprint(
    val field: SmartSuggestionField,
    val normalizedValue: String,
    /**
     * The band this suggestion was scored at when the fingerprint was built.
     * No longer part of [storageKey] (Slice 2) – kept because the factories
     * still derive it from confidence and because [legacyStorageKeys] needs the
     * band type. Matching is always by key string, never object equality, so
     * two same-value fingerprints at different bands still resolve to one key.
     */
    val confidenceBand: SmartConfidenceBand,
    val source: String = DEFAULT_SOURCE
) {

    /**
     * Stable persistence key. The suggested value is hashed so document
     * content never lands in plain text inside the settings store.
     *
     * Deliberately excludes [confidenceBand]: the same suggestion is scored
     * differently between the pre-save header pass and the full OCR pass, and
     * an ignore/accept must survive that drift. See [legacyStorageKeys] for the
     * old band-scoped format that this key replaces.
     */
    fun storageKey(): String =
        listOf(field.name, source, sha256(normalizedValue))
            .joinToString(separator = ":")

    /**
     * Keys in the pre-drift format `field:band:source:hash`, one per band.
     *
     * Read-side only: a decision persisted before [confidenceBand] was dropped
     * from [storageKey] was stored under whatever band it happened to carry at
     * the time, which we can no longer reconstruct. Matching against every band
     * keeps those decisions honoured after the upgrade. New writes always use
     * [storageKey]; this list is never persisted.
     */
    fun legacyStorageKeys(): List<String> =
        SmartConfidenceBand.entries.map { band ->
            listOf(field.name, band.name, source, sha256(normalizedValue))
                .joinToString(separator = ":")
        }

    companion object {
        const val DEFAULT_SOURCE = "analysis_v1"

        fun forName(
            suggestedName: String,
            analysisConfidence: Float?,
            source: String = DEFAULT_SOURCE
        ): SmartSuggestionFingerprint = SmartSuggestionFingerprint(
            field = SmartSuggestionField.NAME,
            normalizedValue = normalize(suggestedName),
            confidenceBand = SmartConfidenceBand.fromAnalysisConfidence(analysisConfidence),
            source = source
        )

        fun forFolder(
            folderName: String,
            analysisConfidence: Float?,
            source: String = DEFAULT_SOURCE
        ): SmartSuggestionFingerprint = SmartSuggestionFingerprint(
            field = SmartSuggestionField.FOLDER,
            normalizedValue = normalize(folderName),
            confidenceBand = SmartConfidenceBand.fromAnalysisConfidence(analysisConfidence),
            source = source
        )

        fun normalize(value: String): String =
            value.trim().replace(WHITESPACE, " ").lowercase()

        private val WHITESPACE = Regex("\\s+")

        private fun sha256(value: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest(value.toByteArray(Charsets.UTF_8))
                .joinToString(separator = "") { byte -> "%02x".format(byte) }
    }
}

data class SmartFieldPolicy(
    val availability: SmartActionAvailability,
    val reason: SmartPolicyReason,
    val fingerprint: SmartSuggestionFingerprint? = null
) {
    val isVisible: Boolean
        get() = availability != SmartActionAvailability.Hidden

    val isActionable: Boolean
        get() = availability == SmartActionAvailability.ReviewOnly ||
            availability == SmartActionAvailability.Applyable

    companion object {
        fun hidden(reason: SmartPolicyReason): SmartFieldPolicy =
            SmartFieldPolicy(SmartActionAvailability.Hidden, reason)
    }
}

/**
 * Ready-to-render row variant. At most one visible action per surface;
 * anything combined or medium-confidence routes through review.
 */
sealed interface SmartPresentation {
    data object None : SmartPresentation

    /** High-confidence name with a direct, safe CTA. */
    data class ApplyName(val name: String) : SmartPresentation

    /** High-confidence folder with a direct, safe CTA. */
    data class ApplyFolder(val folderName: String) : SmartPresentation

    /** Name and folder both actionable – single "review" entry point. */
    data object ReviewCombined : SmartPresentation

    /** Medium confidence – review only, never one-tap apply. */
    data object ReviewMedium : SmartPresentation
}

data class SmartSuggestionUiInput(
    val ocrDone: Boolean,
    val analysisConfidence: Float?,
    val suggestedName: String?,
    val currentName: String,
    val proposedFolderName: String?,
    val currentFolderId: Long?,
    val category: String?,
    val analysisSource: String = SmartSuggestionFingerprint.DEFAULT_SOURCE,
    /**
     * The name is a qualified title without a recognized type (slice 4d). It is shown for review
     * in the MEDIUM presentation band; [analysisConfidence] is untouched and still decides the
     * folder and the category.
     */
    val isStandaloneTitle: Boolean = false,
    val ignoredFingerprintKeys: Set<String> = emptySet(),
    val acceptedFingerprintKeys: Set<String> = emptySet()
)

data class SmartSuggestionUiDecision(
    val name: SmartFieldPolicy,
    val folder: SmartFieldPolicy,
    val category: SmartFieldPolicy,
    val presentation: SmartPresentation
) {
    val shouldShow: Boolean
        get() = presentation != SmartPresentation.None
}

object SmartSuggestionUiPolicy {

    fun evaluate(input: SmartSuggestionUiInput): SmartSuggestionUiDecision {
        val name = evaluateName(input)
        val folder = evaluateFolder(input)
        val category = evaluateCategory(input)
        return SmartSuggestionUiDecision(
            name = name,
            folder = folder,
            category = category,
            presentation = presentationFor(name, folder, input)
        )
    }

    private fun evaluateName(input: SmartSuggestionUiInput): SmartFieldPolicy {
        return evaluateActionableField(
            input = input,
            value = input.suggestedName,
            field = SmartSuggestionField.NAME,
            blockedReason = { suggested ->
                SmartPolicyReason.MatchesCurrentValue.takeIf {
                    SmartSuggestionFingerprint.normalize(suggested) ==
                        SmartSuggestionFingerprint.normalize(input.currentName)
                }
            }
        )
    }

    /**
     * A fingerprint is considered recorded if the current key matches or any of
     * its legacy (band-scoped) variants does, so decisions persisted before the
     * key format changed keep applying.
     */
    private fun SmartSuggestionFingerprint.isRecordedIn(keys: Set<String>): Boolean =
        storageKey() in keys || legacyStorageKeys().any { it in keys }

    private fun evaluateFolder(input: SmartSuggestionUiInput): SmartFieldPolicy {
        return evaluateActionableField(
            input = input,
            value = input.proposedFolderName,
            field = SmartSuggestionField.FOLDER,
            blockedReason = {
                SmartPolicyReason.AlreadyFiled.takeIf { input.currentFolderId != null }
            }
        )
    }

    /**
     * Shared confidence, decision-memory and action-availability evaluation for
     * name and folder suggestions. Each caller supplies its own semantic block:
     * a name can match the current value, while a folder can already be filed.
     */
    private fun evaluateActionableField(
        input: SmartSuggestionUiInput,
        value: String?,
        field: SmartSuggestionField,
        blockedReason: (String) -> SmartPolicyReason?
    ): SmartFieldPolicy {
        if (!input.ocrDone) return SmartFieldPolicy.hidden(SmartPolicyReason.OcrNotReady)
        val suggested = value?.trim()?.takeIf { it.isNotBlank() }
            ?: return SmartFieldPolicy.hidden(SmartPolicyReason.NoValue)
        blockedReason(suggested)?.let(SmartFieldPolicy::hidden)?.let { return it }
        val band = presentationBand(input, field)
        if (band == SmartConfidenceBand.NONE) {
            return SmartFieldPolicy.hidden(SmartPolicyReason.ConfidenceTooLow)
        }
        val fingerprint = SmartSuggestionFingerprint(
            field = field,
            normalizedValue = SmartSuggestionFingerprint.normalize(suggested),
            confidenceBand = band,
            source = input.analysisSource
        )
        if (fingerprint.isRecordedIn(input.ignoredFingerprintKeys)) {
            return SmartFieldPolicy.hidden(SmartPolicyReason.PreviouslyIgnored)
        }
        if (fingerprint.isRecordedIn(input.acceptedFingerprintKeys)) {
            return SmartFieldPolicy.hidden(SmartPolicyReason.PreviouslyAccepted)
        }
        return when (band) {
            SmartConfidenceBand.HIGH -> SmartFieldPolicy(
                availability = SmartActionAvailability.Applyable,
                reason = SmartPolicyReason.HighConfidence,
                fingerprint = fingerprint
            )
            else -> SmartFieldPolicy(
                availability = SmartActionAvailability.ReviewOnly,
                reason = SmartPolicyReason.MediumConfidence,
                fingerprint = fingerprint
            )
        }
    }

    private fun evaluateCategory(input: SmartSuggestionUiInput): SmartFieldPolicy {
        if (!input.ocrDone) return SmartFieldPolicy.hidden(SmartPolicyReason.OcrNotReady)
        if (input.category.isNullOrBlank()) {
            return SmartFieldPolicy.hidden(SmartPolicyReason.NoValue)
        }
        // Category has no direct CTA anywhere: it may accompany a confirmed
        // folder/edit apply, but on its own it is metadata only.
        return SmartFieldPolicy(
            availability = SmartActionAvailability.ContextOnly,
            reason = SmartPolicyReason.ContextMetadata
        )
    }

    /**
     * The analysis band, except that a stand-alone title name is presented as MEDIUM: review only,
     * never one-tap apply. Folders and categories keep the analysis band.
     */
    private fun presentationBand(input: SmartSuggestionUiInput, field: SmartSuggestionField): SmartConfidenceBand {
        val analysisBand = SmartConfidenceBand.fromAnalysisConfidence(input.analysisConfidence)
        val standaloneName = field == SmartSuggestionField.NAME && input.isStandaloneTitle
        return if (standaloneName && analysisBand == SmartConfidenceBand.NONE) SmartConfidenceBand.MEDIUM else analysisBand
    }

    private fun presentationFor(
        name: SmartFieldPolicy,
        folder: SmartFieldPolicy,
        input: SmartSuggestionUiInput
    ): SmartPresentation = when {
        name.isActionable && folder.isActionable -> SmartPresentation.ReviewCombined
        name.availability == SmartActionAvailability.Applyable ->
            SmartPresentation.ApplyName(input.suggestedName!!.trim())
        folder.availability == SmartActionAvailability.Applyable ->
            SmartPresentation.ApplyFolder(input.proposedFolderName!!.trim())
        name.availability == SmartActionAvailability.ReviewOnly ||
            folder.availability == SmartActionAvailability.ReviewOnly ->
            SmartPresentation.ReviewMedium
        else -> SmartPresentation.None
    }
}
