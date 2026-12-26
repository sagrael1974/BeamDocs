package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPill
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPillAction
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.widestWordWidth
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailTopBarRow
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession

/**
 * The top row while editing in place (board `B-Wypelnij`): the round Close, the editor's title on
 * the left and Save. It takes the place of the document's own top bar in the same row
 * ([DetailTopBarRow]), so the page below keeps its size. Close goes through the session, which asks
 * before unsaved work is lost and aborts a save in flight instead of leaving; Save applies only to
 * a session with changes and is never cut: the title gives way to it.
 */
@Composable
internal fun DetailEditorTopBar(session: InPlaceSigningSession) {
    DetailTopBarRow(
        modifier = Modifier.semantics {
            isTraversalGroup = true
            traversalIndex = DetailTopBarTraversalIndex
        }
    ) {
        TopActionPill(
            actions = listOf(
                TopActionPillAction(
                    icon = BeamIcons.Close,
                    contentDescription = stringResource(R.string.fill_sign_close),
                    onClick = session::close
                )
            )
        )
        DetailEditorTitle(stringResource(R.string.fill_sign_title), Modifier.weight(1f))
        DetailEditorSaveAction(session)
    }
}

/**
 * One line of `titleLarge` while it fits beside Save. A longer title, such as the German one, takes two
 * lines of the first smaller role that keeps its words whole and both lines inside the row's minimum
 * height, so the bar never grows and the page does not move when editing starts. When no role does (large
 * text), it stays one line and ends in an ellipsis.
 */
@Composable
private fun DetailEditorTitle(title: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart) {
        val typography = MaterialTheme.typography
        val measurer = rememberTextMeasurer()
        val width = constraints.maxWidth
        val height = with(LocalDensity.current) { BeamRootControls.roundButtonSize.roundToPx() }
        val twoLines = remember(title, typography, measurer, width, height) {
            measurer.editorTitleTwoLineStyle(title, typography, width, height)
        }
        Text(
            text = title,
            maxLines = if (twoLines == null) 1 else 2,
            overflow = TextOverflow.Ellipsis,
            style = twoLines ?: typography.titleLarge,
            color = BeamColors.current.text
        )
    }
}

/** The role the title takes on two lines, or null when it stays on one: it fits, or no role would do. */
private fun TextMeasurer.editorTitleTwoLineStyle(title: String, typography: Typography, width: Int, height: Int): TextStyle? {
    if (measure(title, typography.titleLarge, softWrap = false).size.width <= width) return null
    return listOf(typography.titleMedium, typography.titleSmall).firstOrNull { role ->
        widestWordWidth(title, role) <= width &&
            measure(title, role, constraints = Constraints(maxWidth = width)).let { it.lineCount <= 2 && it.size.height <= height }
    }
}

/**
 * Save keeps its word while saving; the spinner in the check's place is the progress. Once there is
 * something to save it is the filled `primary` pill, and it stays filled through the save; with
 * nothing to save, or while a field awaits Done, it is off and flat (plan R4, B7). One button
 * for all three, so the bar's layout never moves between them.
 */
@Composable
private fun DetailEditorSaveAction(session: InPlaceSigningSession) {
    val filled = session.canSave || session.isSaving
    val palette = BeamColors.current
    Button(
        onClick = session::save,
        enabled = session.canSave,
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.primary,
            contentColor = palette.onPrimary,
            disabledContainerColor = if (filled) palette.primary else Color.Transparent,
            disabledContentColor = if (filled) palette.onPrimary else BeamStateLayer.current.disabledContent
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = BeamUi.fabElevation,
            disabledElevation = if (filled) BeamUi.fabElevation else BeamElevation.none
        ),
        contentPadding = PaddingValues(start = BeamUi.space16, end = BeamUi.space20),
        modifier = Modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .testTag(DetailEditorSaveTag)
    ) {
        if (session.isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(BeamUi.iconMd),
                color = LocalContentColor.current,
                strokeWidth = BeamUi.borderThin * 2
            )
        } else {
            Icon(BeamIcons.Check, contentDescription = null, modifier = Modifier.size(BeamUi.iconMd))
        }
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.fill_sign_save),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            softWrap = false
        )
    }
}

internal const val DetailEditorSaveTag = "detail_editor_save"
