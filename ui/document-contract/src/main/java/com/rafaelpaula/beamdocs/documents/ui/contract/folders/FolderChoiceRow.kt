package com.rafaelpaula.beamdocs.documents.ui.contract.folders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamFolderTile
import com.rafaelpaula.beamdocs.core.ui.components.BeamSheetIconTile
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSheetTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** The title of a sheet that picks a folder. */
@Composable
fun FolderChoiceTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(
            start = BeamSheetTokens.contentInset,
            top = BeamSheetTokens.titlePaddingTop,
            end = BeamSheetTokens.contentInset,
            bottom = BeamSheetTokens.titlePaddingBottom
        ),
        style = MaterialTheme.typography.headlineMedium,
        color = BeamColors.current.text
    )
}

/**
 * One folder a document can go to, in the Move sheet and in PostScan's folder picker (board
 * B-Przenies). [folderId] null is "no folder": the caller passes its label. The name is never cut.
 */
@Composable
fun FolderChoiceRow(
    folderId: Long?,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val visuals = folderVisualsOf(folderId, label)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(horizontal = BeamSheetTokens.shapeInset),
        shape = RoundedCornerShape(BeamSheetTokens.folderRowRadius),
        color = if (selected) palette.primaryCont else Color.Transparent,
        contentColor = if (selected) palette.onPrimaryCont else palette.text
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamSheetTokens.folderRowMinHeight)
                .padding(horizontal = BeamSheetTokens.contentInset, vertical = BeamSheetTokens.rowPaddingVertical),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamSheetTokens.rowGap)
        ) {
            BeamFolderTile(visuals.tone, visuals.glyph, BeamSheetTokens.iconTile, BeamSheetTokens.folderGlyph)
            ChoiceLabel(label, if (selected) FontWeight.Bold else FontWeight.SemiBold, Modifier.weight(1f))
            if (selected) {
                Icon(
                    imageVector = BeamIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(BeamSheetTokens.actionIcon),
                    tint = palette.primaryLabel
                )
            }
        }
    }
}

/** "New folder" of the same two sheets: first in Move, last in the picker. */
@Composable
fun NewFolderChoiceRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = BeamColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamSheetTokens.folderRowMinHeight)
            .clickable(onClick = onClick)
            .padding(horizontal = BeamSheetTokens.contentInset, vertical = BeamSheetTokens.rowPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamSheetTokens.rowGap)
    ) {
        BeamSheetIconTile(BeamIcons.FolderPlus, container = palette.primaryCont, content = palette.onPrimaryCont)
        ChoiceLabel(stringResource(R.string.new_folder_option), FontWeight.Bold, Modifier.weight(1f), palette.text)
    }
}

/** The line between "New folder" and the folders. */
@Composable
fun FolderChoiceDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = BeamSheetTokens.contentInset, vertical = BeamUi.space4),
        color = BeamColors.current.borderSoft
    )
}

@Composable
private fun ChoiceLabel(text: String, weight: FontWeight, modifier: Modifier, color: Color = Color.Unspecified) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = weight,
        color = color
    )
}
