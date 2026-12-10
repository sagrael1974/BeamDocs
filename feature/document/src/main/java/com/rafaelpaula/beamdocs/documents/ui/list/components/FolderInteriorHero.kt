package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamFolderSquircle
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderVisualsOf

/**
 * The hero and heading of a list scoped to one folder (S3-B3c, sheet R2 a): built only where
 * [isScopedToOneFolder][com.rafaelpaula.beamdocs.documents.ui.list.isScopedToOneFolder] holds and
 * inline Search is closed (P12).
 *
 * @property folderId the folder, `null` for `Bez folderu` (neutral pair, archive glyph).
 * @property name the folder name as the bar names it (`selectedViewLabel`).
 * @property documentCount the folder's own total (`HomeViewCounts.inView`), never a fraction.
 * @property sortLabel the current sort label; the pill opens the screen's one sort dialog.
 */
@Immutable
internal data class FolderInterior(
    val folderId: Long?,
    val name: String,
    val documentCount: Int,
    val sortLabel: String,
    val onSortClick: () -> Unit,
    val sortEnabled: Boolean
)

/** The folder's hero card: squircle, name (at most three lines, full in semantics) and count. */
@Composable
internal fun FolderInteriorHero(interior: FolderInterior, modifier: Modifier = Modifier) {
    val visuals = remember(interior.folderId, interior.name) { folderVisualsOf(interior.folderId, interior.name) }
    val tone = visuals.tone
    val countText = pluralStringResource(
        R.plurals.folder_document_count,
        interior.documentCount,
        interior.documentCount
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(FolderHeroShape)
            .background(tone.container)
            .semantics(mergeDescendants = true) {}
            .testTag(FolderInteriorTestTags.Hero)
            .padding(horizontal = BeamUi.space20, vertical = FolderHeroPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        BeamFolderSquircle(
            tone = tone,
            glyph = visuals.glyph,
            size = FolderHeroSquircleSize,
            glyphSize = FolderHeroGlyphSize
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = interior.name,
                style = MaterialTheme.typography.displayMedium,
                color = tone.content,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .semantics { heading() }
                    .testTag(FolderInteriorTestTags.HeroName)
            )
            Spacer(Modifier.height(BeamUi.space4))
            Text(
                text = countText,
                style = MaterialTheme.typography.labelLarge,
                color = tone.content,
                modifier = Modifier.testTag(FolderInteriorTestTags.HeroCount)
            )
        }
    }
}

/**
 * `Dokumenty` and the outline sort pill. The pill stands on the heading's line while both fit and
 * moves under the heading when they do not; its label wraps rather than being cut.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FolderInteriorHeading(interior: FolderInterior, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag(FolderInteriorTestTags.Heading),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Text(
            text = stringResource(R.string.documents_header),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                // The minimum gap to the pill while both share a line.
                .padding(end = BeamUi.space12)
                .semantics { heading() }
                .testTag(FolderInteriorTestTags.HeadingTitle)
        )
        FolderSortPill(
            label = interior.sortLabel,
            onClick = interior.onSortClick,
            enabled = interior.sortEnabled,
            modifier = Modifier.align(Alignment.CenterVertically)
        )
    }
}

/**
 * Outline pill: at least 44 dp high, drawn inside a clickable target of at least 48 dp (the outer
 * box, clipped to the pill's shape so the ripple follows it).
 */
@Composable
private fun FolderSortPill(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .testTag(FolderInteriorTestTags.SortPill)
            .heightIn(min = BeamUi.minTouchTarget)
            .clip(FolderSortPillShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        FolderSortPillFace(label)
    }
}

@Composable
private fun FolderSortPillFace(label: String) {
    Surface(
        shape = FolderSortPillShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(BeamUi.borderThin, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = FolderSortPillMinHeight)
                .padding(horizontal = BeamUi.space16, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space6)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .testTag(FolderInteriorTestTags.SortLabel)
            )
            Icon(
                imageVector = BeamIcons.ChevronDown,
                contentDescription = null,
                modifier = Modifier.size(FolderSortChevronSize)
            )
        }
    }
}

/** Test tags of the folder interior; production code reads none of them. */
internal object FolderInteriorTestTags {
    const val Hero = "folder_interior_hero"
    const val HeroName = "folder_interior_hero_name"
    const val HeroCount = "folder_interior_hero_count"
    const val Heading = "folder_interior_heading"
    const val HeadingTitle = "folder_interior_heading_title"
    const val SortPill = "folder_interior_sort_pill"
    const val SortLabel = "folder_interior_sort_label"
    const val EmptyFolder = "folder_interior_empty"
    const val ViewAllButton = "folder_interior_view_all"
}

/** Sheet R2 a values (scope section 4); no `docs/design.md` token exists for them. */
private val FolderHeroShape = RoundedCornerShape(32.dp)
private val FolderHeroPaddingVertical = 18.dp
private val FolderHeroSquircleSize = 64.dp
private val FolderHeroGlyphSize = 32.dp
private val FolderSortPillShape = RoundedCornerShape(22.dp)
private val FolderSortPillMinHeight = 44.dp
private val FolderSortChevronSize = 14.dp
