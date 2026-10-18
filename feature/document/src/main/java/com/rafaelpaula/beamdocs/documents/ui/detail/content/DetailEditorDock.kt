package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailEditorToolbar
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrDockToRailGap
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRailActionEntry
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRailActionSpec
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailBottomChrome
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailWorkspaceLayout
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind

/**
 * The bottom slot while editing: what signing says about the session, over the tool
 * bar. Stacked under the page it reserves the reading dock's height, so the page keeps
 * its size when editing starts; beside the page the column already holds that size. A
 * document that cannot be edited gets the explanation and no tools.
 */
@Composable
internal fun DetailEditorDock(
    signingUi: InPlaceSigningUi,
    session: InPlaceSigningSession,
    onChooseSignature: () -> Unit
) {
    val reservesDockHeight = !rememberDetailWorkspaceLayout().isSideBySide
    val signingChromeHeight = rememberDetailBottomChrome().signingChromeHeight
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (reservesDockHeight) Modifier.heightIn(min = signingChromeHeight) else Modifier),
        verticalArrangement = Arrangement.spacedBy(DetailOcrDockToRailGap, Alignment.Bottom)
    ) {
        signingUi.ContextRow(
            session = session,
            onChangeSignature = onChooseSignature,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20)
        )
        if (detailSigningPhase(session) != DetailSigningPhase.Unavailable) {
            DetailEditorToolbar(tools = detailEditorTools(session, onChooseSignature))
        }
    }
}

/** Text, Date, Check mark and Signature, in the order the editor adds them. */
@Composable
private fun detailEditorTools(
    session: InPlaceSigningSession,
    onChooseSignature: () -> Unit
): List<DetailRailActionEntry> {
    val addEnabled = session.canAddElement
    fun add(kind: SigningAddKind): () -> Unit = { session.addElement(kind) }
    val text = stringResource(R.string.stamp_menu_text)
    val date = stringResource(R.string.stamp_menu_date)
    val check = stringResource(R.string.stamp_menu_check)
    val signature = stringResource(R.string.fill_sign_tool_signature)
    return listOf(
        DetailRailActionEntry(
            spec = DetailRailActionSpec(BeamIcons.Edit, text, text, enabled = addEnabled),
            onClick = add(SigningAddKind.Text)
        ),
        DetailRailActionEntry(
            spec = DetailRailActionSpec(BeamIcons.DueDate, date, date, enabled = addEnabled),
            onClick = add(SigningAddKind.Date)
        ),
        DetailRailActionEntry(
            spec = DetailRailActionSpec(BeamIcons.Check, check, check, enabled = addEnabled),
            onClick = add(SigningAddKind.CheckMark)
        ),
        DetailRailActionEntry(
            // The signature has no element limit of its own; it waits only for the load and a save.
            spec = DetailRailActionSpec(
                BeamIcons.Signature,
                signature,
                signature,
                enabled = detailSigningPhase(session) == DetailSigningPhase.Editing && !session.isSaving
            ),
            onClick = onChooseSignature
        )
    )
}
