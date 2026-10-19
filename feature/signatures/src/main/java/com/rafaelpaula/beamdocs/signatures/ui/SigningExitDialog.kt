package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamUnsavedChangesDialog

/**
 * The question Back or close asks when leaving would lose unsaved work, while the session
 * holds it open. Dismissing it keeps editing. See [SigningExitReducer].
 */
@Composable
internal fun SigningExitDialog(session: SignDocumentSession) {
    if (!session.state.confirmingExit) return
    val exit = session.exit
    BeamUnsavedChangesDialog(
        title = stringResource(R.string.fill_sign_exit_title),
        message = stringResource(R.string.fill_sign_exit_body),
        save = BeamDialogAction(stringResource(R.string.fill_sign_save), exit.onSave),
        discard = BeamDialogAction(stringResource(R.string.fill_sign_exit_discard), exit.onDiscard),
        keepEditingLabel = stringResource(R.string.fill_sign_exit_keep_editing),
        onKeepEditing = exit.onKeepEditing
    )
}
