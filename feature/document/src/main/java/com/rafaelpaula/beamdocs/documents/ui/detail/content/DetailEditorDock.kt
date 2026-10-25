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
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailEditorCardInsets
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrDockToRailGap
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRailActionEntry
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRailActionSpec
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailBottomChrome
import com.rafaelpaula.beamdocs.documents.ui.detail.components.rememberDetailWorkspaceLayout
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.SelectionToolbarMode
import com.rafaelpaula.beamdocs.signing.ui.SigningAddKind

/**
 * The bottom slot while editing: what signing says about the session, over the tool
 * bar. Stacked under the page it reserves the reading dock's height, so the page keeps
 * its size when editing starts; beside the page the column already holds that size. A
 * document that cannot be edited gets the explanation and no tools. While a text is
 * typed the row is the field above the keyboard alone: no tools and no reserved height,
 * so the page keeps what the keyboard leaves. Beside the page the column also carries the
 * selected element's actions, which float next to the element under the page.
 */
@Composable
internal fun DetailEditorDock(
    signingUi: InPlaceSigningUi,
    session: InPlaceSigningSession,
    onChooseSignature: () -> Unit
) {
    val isEditingText = session.isEditingText
    val isSideBySide = rememberDetailWorkspaceLayout().isSideBySide
    val reservesDockHeight = !isSideBySide && !isEditingText
    val signingChromeHeight = rememberDetailBottomChrome().signingChromeHeight
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (reservesDockHeight) Modifier.heightIn(min = signingChromeHeight) else Modifier),
        verticalArrangement = Arrangement.spacedBy(DetailOcrDockToRailGap, Alignment.Bottom)
    ) {
        // Beside the page, the selected element's actions stand here: the landscape page is
        // narrower than their toolbar, which would hang off it over the page's own fields.
        if (isSideBySide) {
            signingUi.SelectionToolbar(
                session = session,
                mode = SelectionToolbarMode.Docked,
                onChangeSignature = onChooseSignature,
                // Centred over the tool bar's card.
                modifier = Modifier.fillMaxWidth().detailEditorCardInsets()
            )
        }
        signingUi.ContextRow(
            session = session,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20)
        )
        if (detailSigningPhase(session) != DetailSigningPhase.Unavailable && !isEditingText) {
            DetailEditorToolbar(tools = detailEditorTools(session, onChooseSignature))
        }
    }
}

/**
 * Text, Date, Check mark and Signature, in the order the editor adds them. The first three
 * arm a tap on the page and show selected while armed; Signature opens its source sheet.
 */
@Composable
private fun detailEditorTools(
    session: InPlaceSigningSession,
    onChooseSignature: () -> Unit
): List<DetailRailActionEntry> {
    val armed = session.armedTool
    // The armed tool stays usable at the limit, so it can still be put away.
    fun enabled(kind: SigningAddKind) = session.canAddElement || armed == kind
    fun arm(kind: SigningAddKind): () -> Unit = { session.armTool(kind) }
    val text = stringResource(R.string.stamp_menu_text)
    val date = stringResource(R.string.stamp_menu_date)
    // The tool's own word ("Zaznacz" in Polish); stamp_menu_check names the placed mark.
    val check = stringResource(R.string.fill_sign_tool_check)
    val signature = stringResource(R.string.fill_sign_tool_signature)
    return listOf(
        DetailRailActionEntry(
            spec = DetailRailActionSpec(
                BeamIcons.Edit, text, text,
                enabled = enabled(SigningAddKind.Text),
                isSelected = armed == SigningAddKind.Text
            ),
            onClick = arm(SigningAddKind.Text)
        ),
        DetailRailActionEntry(
            spec = DetailRailActionSpec(
                BeamIcons.DueDate, date, date,
                enabled = enabled(SigningAddKind.Date),
                isSelected = armed == SigningAddKind.Date
            ),
            onClick = arm(SigningAddKind.Date)
        ),
        DetailRailActionEntry(
            spec = DetailRailActionSpec(
                BeamIcons.Check, check, check,
                enabled = enabled(SigningAddKind.CheckMark),
                isSelected = armed == SigningAddKind.CheckMark
            ),
            onClick = arm(SigningAddKind.CheckMark)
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
