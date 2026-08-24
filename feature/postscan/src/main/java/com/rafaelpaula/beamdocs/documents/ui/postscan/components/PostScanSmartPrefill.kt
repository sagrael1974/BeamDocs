package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartOutcome
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartNamePrivacyUiState

/**
 * Display trust of a Smart suggestion, driving the strip's two states:
 * [HIGH] → "Smart named: X", [MEDIUM] → "Smart proposes: X". This is the
 * *display* band, kept consistent with Detail via [RecognitionThresholds];
 * the separate, higher auto-apply threshold lives in Slice 5.
 */
internal enum class PostScanSmartTrust { HIGH, MEDIUM, NONE }

/**
 * Draft-independent view of what Smart currently suggests for a document.
 *
 * Every value is derived against the document's stable baseline
 * (`document.displayName`), never against the live draft. This is the whole
 * point of the type: once the draft equals the suggestion, the old
 * `takeIf { it != name }` logic made the suggestion vanish and the sheet went
 * empty (F3). Here the suggestion persists regardless of what the user has
 * typed.
 */
internal data class PostScanSmartSuggestion(
    val name: String?,
    val folderName: String?,
    val trust: PostScanSmartTrust,
    val isAnalyzing: Boolean,
    /**
     * True when analysis produced a name but suppressed it for privacy. A
     * separate flag, never folded into [trust]: "kept private" is a confident
     * decision to hide, not low confidence (principle 9).
     */
    val namePrivacyKeptPrivate: Boolean
) {
    val hasAnything: Boolean get() = name != null || folderName != null
}

/**
 * Builds the draft-independent [PostScanSmartSuggestion].
 *
 * @param analysisConfidence not in the original plan sketch; added so the
 *   HIGH/MEDIUM split matches Detail's [RecognitionThresholds] bands. Without
 *   it PostScan and Detail would disagree on trust, which Slice 7 (parity)
 *   relies on. The auto-apply *threshold* is still separate (Slice 5).
 */
internal fun postScanSmartSuggestion(
    baselineName: String,
    suggestedName: String?,
    analysisConfidence: Float?,
    learnedTitleProposal: String?,
    canAutoPrefillLearnedTitle: Boolean,
    preSaveHeaderName: String?,
    preSaveHeaderIsHighConfidence: Boolean,
    proposedFolderName: String?,
    maxFolderNameLength: Int,
    ocrStatus: OcrStatus,
    preSaveHeaderRunning: Boolean,
    namePrivacyState: SmartNamePrivacyUiState?
): PostScanSmartSuggestion {
    fun distinctFromBaseline(value: String?): String? =
        value?.trim()?.takeIf { it.isNotBlank() && !it.equals(baselineName.trim(), ignoreCase = false) }

    val learned = distinctFromBaseline(learnedTitleProposal)?.takeIf { canAutoPrefillLearnedTitle }
    val fullOcr = distinctFromBaseline(suggestedName)
    val header = distinctFromBaseline(preSaveHeaderName)
    val keptPrivate = namePrivacyState == SmartNamePrivacyUiState.KeptPrivate

    // Priority: the user's own learned title (principle 5) outranks a fresh
    // model suggestion, which outranks the pre-save header guess.
    val name: String?
    val nameTrust: PostScanSmartTrust
    when {
        learned != null -> {
            name = learned
            nameTrust = PostScanSmartTrust.HIGH
        }
        fullOcr != null -> {
            name = fullOcr
            nameTrust = if (RecognitionThresholds.isDetected(analysisConfidence)) {
                PostScanSmartTrust.HIGH
            } else {
                PostScanSmartTrust.MEDIUM
            }
        }
        header != null -> {
            name = header
            nameTrust = if (preSaveHeaderIsHighConfidence) {
                PostScanSmartTrust.HIGH
            } else {
                PostScanSmartTrust.MEDIUM
            }
        }
        else -> {
            name = null
            nameTrust = PostScanSmartTrust.NONE
        }
    }

    val folderName = proposedFolderName
        ?.trim()
        ?.takeIf { it.isNotBlank() && it.length <= maxFolderNameLength }

    val trust = when {
        name != null -> nameTrust
        // A confident suggestion exists, just hidden – must not read as NONE.
        keptPrivate -> PostScanSmartTrust.HIGH
        // Folder-only proposals are review material, never a strong "named it".
        folderName != null -> PostScanSmartTrust.MEDIUM
        else -> PostScanSmartTrust.NONE
    }

    val isAnalyzing = preSaveHeaderRunning ||
        ocrStatus == OcrStatus.PENDING ||
        ocrStatus == OcrStatus.PROCESSING

    return PostScanSmartSuggestion(
        name = name,
        folderName = folderName,
        trust = trust,
        isAnalyzing = isAnalyzing,
        namePrivacyKeptPrivate = keptPrivate
    )
}

internal data class PostScanDocumentInfoFolderPresentation(
    val selectedFolderName: String?,
    val proposedFolderName: String?
) {
    val hasProposedFolder: Boolean
        get() = selectedFolderName == null && proposedFolderName != null
}

internal enum class PostScanSmartSuggestionState {
    None,
    Suggested,
    AutoApplied,
    Dismissed,
    ExplicitNoFolder
}

/**
 * The Smart strip has exactly two states (Slice 5 §4): [Hidden], or [Smart] with
 * one destination — the Smart sheet. The old two-role model (a separate
 * auto-prefill-undo strip opening Dokumentinfo) is gone; the "applied" vs
 * "proposed" difference is a presentation detail of the single strip, not a role.
 */
internal enum class PostScanSmartStripRole { Hidden, Smart }

/**
 * The terminal decision the user made in the Smart sheet during one review.
 *
 * Pure state, no confirmation is inferred: merely opening and closing the sheet
 * leaves [None] (Slice 3 §5). Consumed by outcome computation (Slice 3) and the
 * sheet's three actions (Slice 6).
 */
internal enum class PostScanSheetDecision { None, Confirmed, Corrected, Rejected }

/**
 * Maps one field's review state to its [SmartOutcome] (Slice 3 §4).
 *
 * Same rules for name and folder. Merely opening the sheet is not consent:
 * [PostScanSheetDecision.None] means no sheet decision was taken, so the outcome
 * falls back to what auto-apply and the draft imply. Seeing a suggestion and not
 * using it is silenced ([IGNORED_IMPLICIT]) but never punished as a full reject
 * (principle 8).
 */
internal fun postScanFieldOutcome(
    hadVisibleSuggestion: Boolean,
    autoApplied: Boolean,
    sheetDecision: PostScanSheetDecision,
    draftMatchesSuggestion: Boolean
): SmartOutcome {
    if (!hadVisibleSuggestion) return SmartOutcome.NONE
    return when (sheetDecision) {
        PostScanSheetDecision.Confirmed -> SmartOutcome.CONFIRMED
        PostScanSheetDecision.Corrected -> SmartOutcome.CORRECTED
        PostScanSheetDecision.Rejected -> SmartOutcome.REJECTED
        PostScanSheetDecision.None -> when {
            // Auto-applied and still matching: accepted in silence.
            autoApplied && draftMatchesSuggestion -> SmartOutcome.AUTO_APPLIED_UNREVIEWED
            // Auto-applied but the draft was edited elsewhere (e.g. Dokumentinfo).
            autoApplied -> SmartOutcome.CORRECTED
            // Not auto-applied, draft happens to equal it: still silent acceptance.
            draftMatchesSuggestion -> SmartOutcome.AUTO_APPLIED_UNREVIEWED
            // Shown, not used, no decision: silence it without a hard reject.
            else -> SmartOutcome.IGNORED_IMPLICIT
        }
    }
}

internal sealed interface PostScanSmartFolderOption {
    data object Proposed : PostScanSmartFolderOption
    data object NoFolder : PostScanSmartFolderOption
    data class Existing(val folderId: Long) : PostScanSmartFolderOption
}

internal data class PostScanSmartSuggestionApplyPatch(
    val name: String,
    val folderId: Long?,
    val smartState: PostScanSmartSuggestionState,
    val nameApplied: Boolean,
    val nameAccepted: Boolean,
    val folderApplied: Boolean,
    val handledProposedFolderName: String?
)

internal fun postScanSmartStateForSuggestionAvailability(
    current: PostScanSmartSuggestionState,
    hasVisibleSuggestion: Boolean
): PostScanSmartSuggestionState = when {
    current == PostScanSmartSuggestionState.Dismissed -> current
    current == PostScanSmartSuggestionState.ExplicitNoFolder -> current
    current == PostScanSmartSuggestionState.AutoApplied -> current
    hasVisibleSuggestion -> PostScanSmartSuggestionState.Suggested
    else -> PostScanSmartSuggestionState.None
}

internal fun postScanAllowsSmartStrip(state: PostScanSmartSuggestionState): Boolean =
    state != PostScanSmartSuggestionState.Dismissed

/**
 * The single Smart strip is shown ([Smart]) when there is something to review or
 * analysis is running, unless the review was dismissed for this session, the
 * user made a terminal decision in the sheet, or the shared visibility policy
 * has gated a decided (previously ignored/accepted) full-OCR suggestion out
 * ([Slice 7]). A completed review hides the strip immediately so an already
 * handled suggestion does not linger.
 *
 * @param policyAllowsStrip result of the shared [SmartSuggestionUiPolicy] gate,
 *   already OR'd with the bypass reasons (pre-save header without fingerprints,
 *   learned title, analysing/kept-private) so it can only *hide* a decided
 *   full-OCR suggestion here — never the analysing or header strip.
 */
/**
 * Slice 7 gate composition: whether the strip may show, given the shared
 * [SmartSuggestionUiPolicy] result and the bypass reasons. The policy governs
 * only the persisted full-OCR path; the pre-save header has no fingerprints in
 * the DB (§10.3), the learned title is the user's own prior decision
 * (principle 5), and analysing/kept-private are session states — all bypass, so a
 * `false` policy result can only ever hide a *decided* full-OCR suggestion here.
 */
internal fun postScanPolicyAllowsStrip(
    policyShouldShow: Boolean,
    ocrDone: Boolean,
    isAnalyzing: Boolean,
    keptPrivate: Boolean,
    nameIsLearnedTitle: Boolean
): Boolean = policyShouldShow || !ocrDone || isAnalyzing || keptPrivate || nameIsLearnedTitle

internal fun postScanSmartStripRole(
    state: PostScanSmartSuggestionState,
    sheetDecision: PostScanSheetDecision,
    policyAllowsStrip: Boolean,
    hasSuggestionOrAnalyzing: Boolean
): PostScanSmartStripRole = when {
    state == PostScanSmartSuggestionState.Dismissed -> PostScanSmartStripRole.Hidden
    sheetDecision != PostScanSheetDecision.None -> PostScanSmartStripRole.Hidden
    !policyAllowsStrip -> PostScanSmartStripRole.Hidden
    hasSuggestionOrAnalyzing -> PostScanSmartStripRole.Smart
    else -> PostScanSmartStripRole.Hidden
}

internal fun postScanAllowsProposedFolder(state: PostScanSmartSuggestionState): Boolean =
    state != PostScanSmartSuggestionState.Dismissed &&
        state != PostScanSmartSuggestionState.ExplicitNoFolder

internal fun postScanSaveProposedFolderName(
    state: PostScanSmartSuggestionState,
    selectedFolderId: Long?,
    proposedFolderName: String?
): String? = proposedFolderName
    ?.takeIf { selectedFolderId == null }
    ?.takeIf { postScanAllowsProposedFolder(state) }

internal fun postScanDocumentInfoFolderPresentation(
    state: PostScanSmartSuggestionState,
    selectedFolderName: String?,
    proposedFolderName: String?
): PostScanDocumentInfoFolderPresentation =
    PostScanDocumentInfoFolderPresentation(
        selectedFolderName = selectedFolderName,
        proposedFolderName = proposedFolderName
            ?.takeIf { selectedFolderName == null }
            ?.takeIf { postScanAllowsProposedFolder(state) }
    )

/**
 * Patch for `Vorschlag ablehnen` in the Smart sheet (Slice 6 §3).
 *
 * Reverts the draft to the document's baseline name and folder and marks the
 * suggestion [Dismissed] for this session. The caller pairs this with an ignored
 * fingerprint ([onIgnoreSmartSuggestion]) so the rejected suggestion does not
 * come back in Detail — rejecting means "I don't want this", not "not for five
 * seconds" (plan §1). Nothing here is a name/folder *acceptance*, so all the
 * applied/accepted flags are false.
 */
internal fun postScanRejectSuggestionPatch(
    baselineName: String,
    baselineFolderId: Long?
): PostScanSmartSuggestionApplyPatch = PostScanSmartSuggestionApplyPatch(
    name = baselineName,
    folderId = baselineFolderId,
    smartState = PostScanSmartSuggestionState.Dismissed,
    nameApplied = false,
    nameAccepted = false,
    folderApplied = false,
    handledProposedFolderName = null
)
