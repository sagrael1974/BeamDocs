package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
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

/** Save keeps its word while saving; the spinner beside it is the progress. */
@Composable
private fun DetailEditorSaveAction(session: InPlaceSigningSession) {
    TextButton(
        onClick = session::save,
        enabled = session.canSave,
        modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
    ) {
        if (session.isSaving) {
            CircularProgressIndicator(
                modifier = Modifier.size(BeamUi.iconSm),
                strokeWidth = BeamUi.borderThin * 2
            )
            Spacer(Modifier.width(BeamUi.space8))
        }
        Text(stringResource(R.string.fill_sign_save))
    }
}
