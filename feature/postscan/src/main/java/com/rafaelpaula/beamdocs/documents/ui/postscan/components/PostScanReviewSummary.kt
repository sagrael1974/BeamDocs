package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamFolderSquircle
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewMetrics
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewShapes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.folderVisualsOf
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * The two editable values the review saves: name and folder, each its own card,
 * [BeamUi.space8] apart (`postscan-b-screen`, board row 8).
 *
 * They are rendered unconditionally. These are the values the save contract will
 * commit, not an unapplied proposal, so a pending Smart suggestion sits below
 * them instead of taking their place.
 *
 * [nameInteractive] `false` is the handoff curtain: its name card's Clear slot is drawn but inert.
 */
@Composable
internal fun PostScanReviewSummary(
    info: PostScanDocumentInfo,
    actions: PostScanDocumentInfoActions,
    nameInteractive: Boolean = true
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        PostScanNameField(
            value = info.name,
            onValueChange = actions.onNameChange,
            interactive = nameInteractive
        )
        PostScanReviewFolderCard(
            selectedFolderId = info.selectedFolderId,
            selectedFolderName = info.selectedFolderName,
            onClick = actions.onFolderClick
        )
    }
}

/**
 * The folder card (board row 6): the folder's squircle in its tone with its glyph, the label and
 * the folder Save writes, and a chevron. A folder that does not resolve to a name is drawn as
 * "Bez folderu" with the neutral pair and the archive glyph, so text and colour never disagree.
 */
@Composable
private fun PostScanReviewFolderCard(
    selectedFolderId: Long?,
    selectedFolderName: String?,
    onClick: () -> Unit
) {
    val palette = postScanPalette()
    // Exactly the folder Save writes. A Smart proposal is never substituted here;
    // it waits in the card below until the user applies it.
    val value = selectedFolderName ?: stringResource(R.string.no_folder)
    val isUnassigned = selectedFolderName == null
    val visuals = folderVisualsOf(selectedFolderId.takeIf { !isUnassigned }, selectedFolderName)
    val label = stringResource(R.string.review_folder_label)
    val shape = BeamReviewShapes.card
    // One target for the whole card, chevron included: the picker is what the card
    // is for, so there is nothing here to hit beside it.
    Row(
        modifier = Modifier
            .testTag(PostScanReviewTestTags.FolderCard)
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface, shape)
            .clickable(onClick = onClick)
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(start = BeamUi.space10, end = BeamUi.space16, top = BeamUi.space10, bottom = BeamUi.space10)
            .semantics { contentDescription = "$label, $value" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        BeamFolderSquircle(
            tone = visuals.tone,
            glyph = visuals.glyph,
            size = BeamReviewMetrics.folderSquircle,
            glyphSize = BeamReviewMetrics.folderGlyph,
            modifier = Modifier
                .testTag(PostScanReviewTestTags.FolderSquircle)
                .clearAndSetSemantics {}
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = BeamType.statusLabel,
                color = palette.textSub
            )
            Text(
                text = value,
                style = BeamType.cardTitle,
                color = if (isUnassigned) BeamColors.current.primaryLabel else palette.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = BeamIcons.ChevronRight,
            contentDescription = null,
            tint = palette.textSub,
            modifier = Modifier
                .size(BeamReviewMetrics.chevron)
                .testTag(PostScanReviewTestTags.FolderChevron)
        )
    }
}
