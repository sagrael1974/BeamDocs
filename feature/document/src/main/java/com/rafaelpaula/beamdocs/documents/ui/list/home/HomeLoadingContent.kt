package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeSurface
import com.rafaelpaula.beamdocs.core.ui.debug.StartupSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.components.ListSkeletonBlock
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentRowTextStart
import kotlinx.coroutines.delay

/**
 * How long Start stays blank before its skeleton shows. A result that arrives sooner replaces the
 * blank page directly, so a fast read never flashes placeholders.
 */
internal const val HOME_SKELETON_DELAY_MS = 150L

/**
 * Start before its first read: blank, then - once the read takes [HOME_SKELETON_DELAY_MS] - a
 * static skeleton of the result list. No spinner, text, counts or folder names.
 *
 * [leaving] is true while the result already replaces this page. The decision is taken in
 * composition, in the frame that also composes the result, so a result that lands as the delay runs
 * out is never preceded by a skeleton; a skeleton already shown stays while the page fades out.
 */
@Composable
internal fun HomeLoadingContent(leaving: Boolean) {
    var delayElapsed by remember { mutableStateOf(false) }
    var skeletonShown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(HOME_SKELETON_DELAY_MS)
        delayElapsed = true
    }
    val showSkeleton = skeletonShown || (delayElapsed && !leaving)
    if (!showSkeleton) return
    if (!skeletonShown) SideEffect { skeletonShown = true }
    StartupProbeSurface(StartupSurface.HOME_SKELETON)
    BeamAdaptiveContent { adaptive ->
        HomeLoadingSkeleton(horizontalPadding = adaptive.screenPaddingHorizontal)
    }
}

/**
 * The result list in outline: its section heading, then document rows with the card's geometry,
 * starting where the list's first item starts.
 */
@Composable
private fun HomeLoadingSkeleton(horizontalPadding: Dp) {
    val metrics = DocumentCardMetrics(
        thumbnailSize = BeamUi.homeCardThumbnailSize,
        verticalPadding = BeamUi.homeCardVerticalPadding
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag(DocumentListTestTags.HomeLoadingSkeleton)
            .padding(start = horizontalPadding, end = horizontalPadding, top = BeamUi.space12)
    ) {
        // One line of the section heading, so the rows below start where the result's rows start.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(sectionHeadingLineHeight()),
            contentAlignment = Alignment.CenterStart
        ) {
            ListSkeletonBlock(
                modifier = Modifier
                    .fillMaxWidth(HeadingWidthFraction)
                    .height(BeamUi.space16)
            )
        }
        Spacer(Modifier.height(BeamUi.space12))
        repeat(HomeSkeletonRowCount) { index ->
            HomeSkeletonRow(index = index, metrics = metrics)
        }
    }
}

/** The height `Text` gives one line of the section heading; measured, never drawn. */
@Composable
private fun sectionHeadingLineHeight(): Dp {
    val measurer = rememberTextMeasurer()
    val style = BeamType.sectionHeader
    val heightPx = remember(measurer, style) {
        measurer.measure(text = " ", style = style, maxLines = 1).size.height
    }
    return with(LocalDensity.current) { heightPx.toDp() }
}

@Composable
private fun HomeSkeletonRow(index: Int, metrics: DocumentCardMetrics) {
    val thumbnailSize = metrics.stableThumbnailSize
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(DocumentListTestTags.HomeLoadingSkeletonRow)
    ) {
        if (index > 0) {
            HorizontalDivider(
                modifier = Modifier.padding(start = documentRowTextStart(thumbnailSize)),
                thickness = BeamUi.borderHairline,
                color = BeamColors.current.borderSoft
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = metrics.outerMinHeight)
                .padding(end = BeamUi.space12, top = metrics.verticalPadding, bottom = metrics.verticalPadding),
            verticalAlignment = Alignment.Top
        ) {
            ListSkeletonBlock(
                modifier = Modifier.size(thumbnailSize),
                radius = BeamUi.thumbnailRadius
            )
            Spacer(Modifier.width(BeamUi.space12))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = BeamUi.space4),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                ListSkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth(TitleWidthFractions[index % TitleWidthFractions.size])
                        .height(BeamUi.space16)
                )
                ListSkeletonBlock(
                    modifier = Modifier
                        .fillMaxWidth(MetaWidthFraction)
                        .height(BeamUi.space12)
                )
            }
        }
    }
}

private const val HomeSkeletonRowCount = 4
private const val HeadingWidthFraction = 0.36f
private const val MetaWidthFraction = 0.42f
private val TitleWidthFractions = listOf(0.76f, 0.58f, 0.68f)
