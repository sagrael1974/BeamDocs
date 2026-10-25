package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession

/**
 * The top row while editing in place: close, the editor's title and Save. It takes the
 * place of the document's own top bar at the same height, so the page below keeps its
 * size. Close goes through the session, which asks before unsaved work is lost and
 * aborts a save in flight instead of leaving; Save applies only to a session with
 * changes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailEditorTopBar(session: InPlaceSigningSession) {
    val palette = postScanPalette()
    CenterAlignedTopAppBar(
        modifier = Modifier.semantics {
            isTraversalGroup = true
            traversalIndex = DetailTopBarTraversalIndex
        },
        title = {
            Text(
                text = stringResource(R.string.fill_sign_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall
            )
        },
        navigationIcon = {
            IconButton(onClick = session::close) {
                Icon(BeamIcons.Close, contentDescription = stringResource(R.string.fill_sign_close))
            }
        },
        actions = { DetailEditorSaveAction(session) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = palette.bg,
            navigationIconContentColor = palette.text
        )
    )
}

/**
 * Save keeps its word while saving; the spinner beside it is the progress. Once there is
 * something to save it is the filled Sage button, and it stays filled through the save; with
 * nothing to save, or while a field awaits Done, it is off and flat (plan R4, B7). One button
 * for both, so the bar's layout never moves between them.
 */
@Composable
private fun DetailEditorSaveAction(session: InPlaceSigningSession) {
    val filled = session.canSave || session.isSaving
    val scheme = MaterialTheme.colorScheme
    Button(
        onClick = session::save,
        enabled = session.canSave,
        colors = ButtonDefaults.buttonColors(
            disabledContainerColor = if (filled) scheme.primary else Color.Transparent,
            disabledContentColor = if (filled) scheme.onPrimary else BeamStateLayer.current.disabledContent
        ),
        modifier = Modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .testTag(DetailEditorSaveTag)
    ) {
        if (session.isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(BeamUi.iconSm),
                color = LocalContentColor.current,
                strokeWidth = BeamUi.borderThin * 2
            )
            Spacer(Modifier.width(BeamUi.space8))
        }
        Text(stringResource(R.string.fill_sign_save))
    }
}

internal const val DetailEditorSaveTag = "detail_editor_save"
