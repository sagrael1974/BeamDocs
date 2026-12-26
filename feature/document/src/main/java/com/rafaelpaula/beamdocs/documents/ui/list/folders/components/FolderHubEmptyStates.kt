package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateBlock
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustration
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustrationGap
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustrationKind
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStatePrimaryAction

@Composable
internal fun FolderHubNoCustomFoldersEmpty(
    onCreateFolderClick: () -> Unit
) {
    EmptyStateBlock(
        title = stringResource(R.string.folders_empty_no_documents_title),
        modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.space24),
        body = stringResource(R.string.folders_empty_body),
        art = { EmptyStateIllustration(kind = EmptyStateIllustrationKind.Folder) },
        artGap = EmptyStateIllustrationGap
    ) {
        EmptyStatePrimaryAction(
            label = stringResource(R.string.folders_empty_create_first_folder),
            icon = BeamIcons.FolderPlus,
            onClick = onCreateFolderClick
        )
    }
}

/** "Utwórz folder „…”" under the search no-results block in Dokumenty; it closes Search when it succeeds. */
@Composable
internal fun FolderHubCreateFromSearchButton(
    name: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.buttonHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = BeamColors.current.primary,
            contentColor = BeamColors.current.onPrimary
        )
    ) {
        Icon(
            imageVector = BeamIcons.FolderPlus,
            contentDescription = null,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.folders_search_create_folder_from_query, name),
            style = BeamType.buttonLabel,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun FolderHubSearchHint(text: String) {
    Surface(
        color = BeamColors.current.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.md),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(BeamUi.space16)
        )
    }
}
