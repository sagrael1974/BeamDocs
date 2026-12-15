package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPill
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPillAction
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.DetailTopBarTraversalIndex

/**
 * Detail's top bar (`podglad-b-screen`, board `B-Podglad`, rows 4-5): the round Back drawn as the
 * Dokumenty header and PostScan draw their buttons ([TopActionPill]), then the name on the left in
 * `titleLarge`, on the screen's own background. [backLabel] names what Back does ("Wróć", or in the
 * Original "back to the current version").
 */
@Composable
internal fun DocumentDetailTopBar(
    title: String,
    detailChromeVisible: Boolean,
    detailChromeAlpha: Float,
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.cd_back_button),
    onTitleClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
            // The inset set the old Material top bar padded for: Back stays clear of a side navigation bar.
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8)
            .heightIn(min = BeamRootControls.roundButtonSize)
            .testTag(DetailTopBarTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space10)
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
