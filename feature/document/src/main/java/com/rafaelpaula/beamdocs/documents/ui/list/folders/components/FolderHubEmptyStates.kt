package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustration
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustrationKind

@Composable
internal fun FolderHubNoCustomFoldersEmpty(
    onCreateFolderClick: () -> Unit
) {
    val palette = BeamColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space24, vertical = BeamUi.space48),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        EmptyStateIllustration(kind = EmptyStateIllustrationKind.Folder)
        Text(
            text = stringResource(R.string.folders_empty_no_documents_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.folders_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onCreateFolderClick,
            modifier = Modifier
                .padding(top = BeamUi.space12)
                .heightIn(min = BeamUi.minTouchTarget),
            shape = RoundedCornerShape(BeamRadius.pill),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary
            )
        ) {
            Text(
                text = stringResource(R.string.folders_empty_create_first_folder),
                style = BeamType.buttonLabel,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun FolderHubSearchEmpty(
    query: String,
    createFolderName: String? = null,
    onCreateFolderClick: () -> Unit = {}
) {
    Surface(
        color = BeamColors.current.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.folders_search_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.folders_search_empty_body, query),
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (createFolderName != null) {
                Button(
                    onClick = onCreateFolderClick,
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
                        text = stringResource(R.string.folders_search_create_folder_from_query, createFolderName),
                        style = BeamType.buttonLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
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
