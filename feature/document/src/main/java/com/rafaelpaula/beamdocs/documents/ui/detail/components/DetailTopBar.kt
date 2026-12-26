package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPill
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPillAction
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.DetailTopBarTraversalIndex

/**
 * Detail's top bar (`podglad-b-screen`, board `B-Podglad`, rows 4-5): the round Back drawn as the
 * Dokumenty header and PostScan draw their buttons ([TopActionPill]), then the name on the left in
 * `titleLarge`, on the screen's own background. [backLabel] names what Back does ("Wróć", or in the
 * Original "back to the current version"). With [isFavorite] the bar ends in the favourite star
 * (`podglad-b-favourite`, row 7); the scaffold passes it only for a loaded document in reading Detail.
 */
@Composable
internal fun DocumentDetailTopBar(
    title: String,
    detailChromeVisible: Boolean,
    detailChromeAlpha: Float,
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.cd_back_button),
    onTitleClick: (() -> Unit)? = null,
    isFavorite: Boolean? = null,
    onFavoriteChange: (Boolean) -> Unit = {}
) {
    DetailTopBarRow(
        modifier = Modifier
            .alpha(detailChromeAlpha)
            .then(
                if (detailChromeVisible) {
                    Modifier.semantics {
                        isTraversalGroup = true
                        traversalIndex = DetailTopBarTraversalIndex
                    }
                } else {
                    Modifier.clearAndSetSemantics { }
                }
            )
    ) {
        TopActionPill(
            actions = listOf(
                TopActionPillAction(
                    icon = BeamIcons.Back,
                    contentDescription = backLabel,
                    enabled = detailChromeVisible,
                    onClick = onBack
                )
            )
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            DocumentDetailTitle(
                title = title,
                onClick = onTitleClick.takeIf { detailChromeVisible }
            )
        }
        if (isFavorite != null) {
            DetailFavoriteStar(
                isFavorite = isFavorite,
                enabled = detailChromeVisible,
                onFavoriteChange = onFavoriteChange
            )
        }
    }
}

/**
 * The row both of Detail's top bars are laid out in, the document's and the editor's
 * (`DetailEditorTopBar`): one owner of the insets, the paddings and the height, so the page below
 * does not move when editing starts.
 */
@Composable
internal fun DetailTopBarRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            // The inset set the old Material top bar padded for: Back stays clear of a side navigation bar.
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8)
            .heightIn(min = BeamRootControls.roundButtonSize)
            .testTag(DetailTopBarTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space10),
        content = content
    )
}

/**
 * The favourite toggle: a 48 dp round button on `surface` like Back, named "Ważne" with an on/off
 * state. On: the filled star in `favoriteStarFill` inside the star's outline in `text`, which holds
 * 3:1 on `surface` where the fill alone does not (light); off: the outline alone.
 */
@Composable
private fun DetailFavoriteStar(isFavorite: Boolean, enabled: Boolean, onFavoriteChange: (Boolean) -> Unit) {
    val palette = BeamColors.current
    val label = stringResource(R.string.favorites)
    val alpha = if (enabled) 1f else BeamStateAlpha.DisabledContent
    Box(
        modifier = Modifier
            .size(BeamRootControls.roundButtonSize)
            .clip(CircleShape)
            .background(palette.surface)
            .toggleable(value = isFavorite, enabled = enabled, role = Role.Checkbox, onValueChange = onFavoriteChange)
            .semantics { contentDescription = label }
            .testTag(DetailFavoriteStarTag),
        contentAlignment = Alignment.Center
    ) {
        val iconModifier = Modifier.size(BeamRootControls.roundButtonIcon)
        if (isFavorite) {
            Icon(BeamIcons.FavoriteFilled, null, iconModifier, tint = palette.favoriteStarFill.copy(alpha = alpha))
        }
        Icon(BeamIcons.Favorite, null, iconModifier, tint = palette.text.copy(alpha = alpha))
    }
}

/**
 * The document's name on one line, shortened in the middle. With [onClick] the
 * name is the rename entry: at least a 48 x 48 dp tap target however short the name,
 * and TalkBack announces it as a button that renames.
 */
@Composable
private fun DocumentDetailTitle(title: String, onClick: (() -> Unit)?) {
    val renameLabel = stringResource(R.string.rename)
    Text(
        text = title,
        maxLines = 1,
        overflow = TextOverflow.MiddleEllipsis,
        style = MaterialTheme.typography.titleLarge,
        color = postScanPalette().text,
        modifier = Modifier
            .testTag(DetailTopBarTitleTag)
            .then(
                if (onClick != null) {
                    Modifier
                        .heightIn(min = BeamUi.minTouchTarget)
                        .widthIn(min = BeamUi.minTouchTarget)
                        .clickable(onClickLabel = renameLabel, role = Role.Button, onClick = onClick)
                        .wrapContentHeight(Alignment.CenterVertically)
                } else {
                    Modifier
                }
            )
    )
}

internal const val DetailTopBarTag = "detail_top_bar"
internal const val DetailTopBarTitleTag = "detail_top_bar_title"
internal const val DetailFavoriteStarTag = "detail_favorite_star"
