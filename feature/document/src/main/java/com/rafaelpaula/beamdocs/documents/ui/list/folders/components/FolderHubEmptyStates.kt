package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubRhythm

@Composable
internal fun FolderHubNoCustomFoldersEmpty(
    hasAnyDocuments: Boolean,
    onCreateFolderClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        color = palette.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FolderHubRhythm.cardHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = palette.primaryCont,
                contentColor = palette.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = BeamIcons.FolderPlus,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.iconLg)
                    )
                }
            }
            Text(
                text = stringResource(
                    if (hasAnyDocuments) {
                        R.string.folders_empty_with_documents_title
                    } else {
                        R.string.folders_empty_no_documents_title
                    }
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(
                    if (hasAnyDocuments) {
                        R.string.folders_empty_body_with_documents
                    } else {
                        R.string.folders_empty_body
                    }
                ),
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onCreateFolderClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamRadius.pill),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                )
            ) {
                Icon(
                    imageVector = BeamIcons.FolderPlus,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = stringResource(R.string.folders_empty_create_first_folder),
                    style = BeamType.buttonLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
                .padding(FolderHubRhythm.cardHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(FolderHubRhythm.headerToContentGap)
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
            modifier = Modifier.padding(FolderHubRhythm.cardHorizontalPadding)
        )
    }
}
