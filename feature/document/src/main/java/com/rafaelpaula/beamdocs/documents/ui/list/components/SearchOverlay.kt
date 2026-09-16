package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags

/** The search field an overlay hosts; the same inputs a [TopLevelInlineSearchRow] takes. */
@Immutable
internal data class SearchOverlayField(
    val query: String,
    val placeholder: String,
    val openRequestVersion: Int,
    val onQueryChange: (String) -> Unit,
    val onFocusChanged: (Boolean) -> Unit,
    val onClose: () -> Unit
)

/** Document selection made inside the results; null while nothing is selected. */
@Immutable
internal data class SearchOverlaySelection(
    val count: Int,
    val onClear: () -> Unit
)

/**
 * Full-screen search shared by Start, Favorites and Folders. It opens from the top-end
 * corner, where each tab keeps its search action, and covers the tab's own header, so the
 * field never depends on how far the tab's list was scrolled.
 *
 * It is a layer inside the screen rather than a route or a dialog: the window, its secure
 * flag and App Lock stay exactly as they are for the tab underneath.
 */
@Composable
internal fun SearchOverlay(
    visible: Boolean,
    field: SearchOverlayField,
    selection: SearchOverlaySelection?,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
    results: @Composable () -> Unit
) {
    val reducedMotion = rememberBeamReducedMotionEnabled()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = searchOverlayEnter(reducedMotion),
        exit = searchOverlayExit(reducedMotion)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                // An opaque layer must also be opaque to touch; the tab underneath keeps its list.
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top))
                .imePadding()
                .testTag(DocumentListTestTags.SearchOverlay)
        ) {
            if (selection != null) {
                SearchOverlaySelectionHeader(
                    selection = selection,
                    modifier = Modifier.padding(horizontal = horizontalPadding)
                )
            }
            TopLevelInlineSearchRow(
                query = field.query,
                placeholder = field.placeholder,
                openRequestVersion = field.openRequestVersion,
                onQueryChange = field.onQueryChange,
                onFocusChanged = field.onFocusChanged,
                onClose = field.onClose,
                modifier = Modifier.padding(
                    start = horizontalPadding,
                    top = BeamUi.space8,
                    end = horizontalPadding,
                    bottom = BeamUi.space12
                )
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                results()
            }
        }
    }
}

@Composable
private fun SearchOverlaySelectionHeader(
    selection: SearchOverlaySelection,
    modifier: Modifier = Modifier
) {
    BeamTopLevelHeader(
        titleContent = {
            Text(
                text = stringResource(R.string.selection_count, selection.count),
                style = BeamScreenTitleStyle.copy(fontWeight = FontWeight.Bold),
                color = BeamColors.current.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            IconButton(
                onClick = selection.onClear,
                modifier = Modifier.size(BeamUi.minTouchTarget)
            ) {
                Icon(
                    imageVector = BeamIcons.Close,
                    contentDescription = stringResource(R.string.cd_clear_selection)
                )
            }
        }
    )
}

private val SearchOverlayOrigin = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0f)
private const val SearchOverlayCollapsedScale = 0.92f

private fun searchOverlayEnter(reducedMotion: Boolean): EnterTransition =
    if (reducedMotion) {
        fadeIn(animationSpec = BeamMotion.fast())
    } else {
        fadeIn(animationSpec = BeamMotion.fast()) + scaleIn(
            animationSpec = BeamMotion.emphasized(),
            initialScale = SearchOverlayCollapsedScale,
            transformOrigin = SearchOverlayOrigin
        )
    }

private fun searchOverlayExit(reducedMotion: Boolean): ExitTransition =
    if (reducedMotion) {
        fadeOut(animationSpec = BeamMotion.fast())
    } else {
        fadeOut(animationSpec = BeamMotion.fast()) + scaleOut(
            animationSpec = BeamMotion.fast(),
            targetScale = SearchOverlayCollapsedScale,
            transformOrigin = SearchOverlayOrigin
        )
    }
