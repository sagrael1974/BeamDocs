package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeSurface
import com.rafaelpaula.beamdocs.core.ui.debug.StartupSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentCard
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentRowStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.components.ListSkeletonBlock
import com.rafaelpaula.beamdocs.documents.ui.list.components.rememberDelayedLoadingPlaceholder
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentRowTextStart

/**
 * How long Start stays blank before its skeleton shows. A result that arrives sooner replaces the
 * blank page directly, so a fast read never flashes placeholders.
 */
internal const val HOME_SKELETON_DELAY_MS = 150L

/** Marks the tray-sized slot of a card-style skeleton row, for the test that matches it to the card. */
internal const val HOME_SKELETON_TRAY_TAG = "home_loading_skeleton_tray"

/** Marks the title bar of a card-style skeleton row, for the test that holds it to the tray's role. */
internal const val HOME_SKELETON_BAR_TAG = "home_loading_skeleton_bar"

/**
 * Start before its first read: blank, then - once the read takes [HOME_SKELETON_DELAY_MS] - a
 * static skeleton of the result list. No spinner, text, counts or folder names. [leaving] is true
 * while the result already replaces this page ([rememberDelayedLoadingPlaceholder]).
 */
@Composable
internal fun HomeLoadingContent(leaving: Boolean) {
    if (!rememberDelayedLoadingPlaceholder(HOME_SKELETON_DELAY_MS, leaving)) return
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
    val style = BeamDocumentRowStyle.current()
    if (style.isCard) {
        HomeSkeletonCard(index = index, style = style)
        return
    }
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
            SkeletonTextLines(
                index = index,
                modifier = Modifier
                    .weight(1f)
                    .padding(top = BeamUi.space4)
            )
        }
    }
}

/**
 * The skeleton row under a card style: the card's container (radius, outline, gap above), its
 * minimum height and a tray-sized slot, so the result replaces it without a jump. The container and
 * the slot are tagged for the test that holds them to the loaded card's bounds.
 */
@Composable
private fun HomeSkeletonCard(index: Int, style: BeamDocumentRowStyle) {
    val palette = BeamColors.current
    val shape = RoundedCornerShape(BeamDocumentCard.radius)
    Column(modifier = Modifier.fillMaxWidth()) {
        if (index > 0) Spacer(Modifier.height(style.gap))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(DocumentListTestTags.HomeLoadingSkeletonRow)
                .heightIn(min = style.minHeight ?: BeamDocumentCard.minHeight)
                .clip(shape)
                .background(palette.surface)
                .border(BeamUi.borderThin, palette.borderSoft, shape)
                .padding(
                    start = BeamDocumentCard.paddingStart,
                    top = BeamDocumentCard.paddingTop,
                    end = BeamDocumentCard.paddingEnd,
                    bottom = BeamDocumentCard.paddingBottom
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // On the card the blocks take the loaded card's tray role, so they stand out from its fill.
            CardSkeletonBlock(
                modifier = Modifier
                    .size(width = BeamDocumentCard.trayWidth, height = BeamDocumentCard.trayHeight)
                    .testTag(HOME_SKELETON_TRAY_TAG),
                radius = BeamDocumentCard.trayRadius
            )
            Spacer(Modifier.width(BeamDocumentCard.textGap))
            SkeletonTextLines(index = index, modifier = Modifier.weight(1f), onCard = true)
        }
    }
}

/** A placeholder block on a card: the loaded card's tray fill (`surfaceRaised`), static like [ListSkeletonBlock]. */
@Composable
private fun CardSkeletonBlock(modifier: Modifier, radius: Dp = BeamRadius.sm) {
    Box(modifier = modifier.clip(RoundedCornerShape(radius)).background(BeamColors.current.surfaceRaised))
}

@Composable
private fun SkeletonTextLines(index: Int, modifier: Modifier = Modifier, onCard: Boolean = false) {
    val titleModifier = Modifier
        .fillMaxWidth(TitleWidthFractions[index % TitleWidthFractions.size])
        .height(BeamUi.space16)
    val metaModifier = Modifier
        .fillMaxWidth(MetaWidthFraction)
        .height(BeamUi.space12)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        if (onCard) {
            CardSkeletonBlock(titleModifier.testTag(HOME_SKELETON_BAR_TAG))
            CardSkeletonBlock(metaModifier)
        } else {
            ListSkeletonBlock(titleModifier)
            ListSkeletonBlock(metaModifier)
        }
    }
}

private const val HomeSkeletonRowCount = 4
private const val HeadingWidthFraction = 0.36f
private const val MetaWidthFraction = 0.42f
private val TitleWidthFractions = listOf(0.76f, 0.58f, 0.68f)
