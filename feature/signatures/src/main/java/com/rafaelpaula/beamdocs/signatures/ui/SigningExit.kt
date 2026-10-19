package com.rafaelpaula.beamdocs.signatures.ui

/**
 * What leaving the editor does with the session. Each step is the state to show and what
 * follows it; the ViewModel runs it, so this decides and never saves or navigates itself.
 */
internal sealed interface SigningExitStep {
    /** Show [state] and stay in the editor. */
    data class Stay(val state: SignDocumentUiState) : SigningExitStep

    /** Show [state] and save it: a successful save leaves, a failed one stays to be retried. */
    data class Save(val state: SignDocumentUiState) : SigningExitStep

    /** Show [state] and leave; the next entry loads the last saved revision again. */
    data class Leave(val state: SignDocumentUiState) : SigningExitStep

    /** A save is running: closing aborts it, and the session stays with its changes. */
    data object AbortSave : SigningExitStep
}

/** Back and close, and the three answers when leaving would lose unsaved work. */
internal class SigningExitActions(
    val onClose: () -> Unit,
    val onSave: () -> Unit,
    val onDiscard: () -> Unit,
    val onKeepEditing: () -> Unit
)

/**
 * Leaving the editor. Nothing to lose leaves at once; unsaved changes or typed text ask first,
 * with Save, Discard and Keep editing. The question is session state, memory only like the
 * elements, so a rotation asks again and process death drops it with the changes.
 */
internal object SigningExitReducer {

    /**
     * Back or close. Unsaved work is what the page shows - the open field applied - differing
     * from the revision the session opened on, so an empty field alone does not ask.
     */
    fun close(state: SignDocumentUiState, aspectRatio: (String) -> Float): SigningExitStep = when {
        state.isSaving -> SigningExitStep.AbortSave
        SigningTextDraftReducer.shown(state, aspectRatio).hasChanges ->
            SigningExitStep.Stay(state.copy(confirmingExit = true))
        else -> SigningExitStep.Leave(state)
    }

    /**
     * Save: the open field is applied first, as Done would. A field that cannot be applied keeps
     * editing open on it; a session that still cannot save (a signature still importing) stays;
     * one that applying left unchanged just leaves.
     */
    fun save(state: SignDocumentUiState, aspectRatio: (String) -> Float): SigningExitStep {
        val answered = state.copy(confirmingExit = false)
        val applied = SigningTextDraftReducer.apply(answered, aspectRatio) ?: answered
        return when {
            applied.textDraft != null -> SigningExitStep.Stay(applied)
            !applied.hasChanges -> SigningExitStep.Leave(applied)
            !applied.canSave -> SigningExitStep.Stay(applied)
            else -> SigningExitStep.Save(applied)
        }
    }

    /** Discard: the changes and the open field go; the document stays as it was last saved. */
    fun discard(state: SignDocumentUiState): SigningExitStep =
        SigningExitStep.Leave(state.copy(confirmingExit = false, textDraft = null))

    /** Keep editing, also Back or a tap outside the question: everything stays as it was. */
    fun keepEditing(state: SignDocumentUiState): SigningExitStep =
        SigningExitStep.Stay(state.copy(confirmingExit = false))
}
