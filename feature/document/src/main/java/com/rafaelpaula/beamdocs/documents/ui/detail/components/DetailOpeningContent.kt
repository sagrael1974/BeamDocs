package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun DetailOpeningContent(
    thumbnailUri: String?,
    detailChromeAlpha: Float,
    onOpeningControlPanelFirstDraw: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .weight(1f)
                    .heightIn(min = DetailPreviewPanelMinHeight),
                shape = RoundedCornerShape(BeamRadius.xl),
                color = if (palette.isDark) palette.surfaceRaised else palette.surface,
                contentColor = palette.text
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = BeamUi.space4,
                            top = BeamUi.space8,
                            end = BeamUi.space4,
                            bottom = BeamUi.space8
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(DetailPdfPageAspectRatio),
                        shape = RoundedCornerShape(BeamRadius.md),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = palette.textSub,
                        tonalElevation = 1.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(DetailPreviewPageInnerPadding),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumbnailUri != null) {
                                AsyncImage(
                                    model = thumbnailUri,
                                    contentDescription = stringResource(R.string.cd_document_thumbnail),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(DetailCollapsedOcrDockSlotHeight))
            DetailOpeningControlPanelPlaceholder(
                modifier = Modifier
                    .documentWorkspaceTelemetry(
                        onPlaced = {},
                        onFirstDraw = onOpeningControlPanelFirstDraw
                    )
                    .alpha(detailChromeAlpha)
            )
        }
    }
}

@Composable
private fun DetailOpeningControlPanelPlaceholder(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val shellHeight = detailBottomRailShellHeight(density.fontScale)
    val actionLabels = listOf(
        stringResource(R.string.post_scan_action_share),
        stringResource(R.string.sign_document_action_short),
        stringResource(R.string.post_scan_action_add_reminder),
        stringResource(R.string.post_scan_action_more)
    )
    val actionLabelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    val actionLabelWidths = remember(actionLabels, density, actionLabelStyle) {
        actionLabels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = actionLabelStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp() + BeamUi.space8
            }
        }
    }
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            )
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(shellHeight)
                .shadow(BeamElevation.raised, shellShape, clip = false)
                .background(
                    if (palette.isDark) {
                        palette.bottomNavContainer.copy(alpha = 0.86f)
                    } else {
                        palette.bottomNavContainer
                    },
                    shellShape
                )
                .border(
                    width = BeamUi.borderHairline,
                    color = palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.86f),
                    shape = shellShape
                )
                .padding(horizontal = BeamUi.space6)
        ) {
            val showLabels = shouldShowDetailDockLabels(
                availableWidth = maxWidth,
                labelWidths = actionLabelWidths,
                fontScale = density.fontScale
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailRailAction(
                    icon = BeamIcons.Share,
                    label = actionLabels[0],
                    contentDescription = stringResource(R.string.cd_share_document),
                    showLabel = showLabels,
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.Signature,
                    label = actionLabels[1],
                    contentDescription = stringResource(R.string.sign_document_action),
                    showLabel = showLabels,
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.Reminder,
                    label = actionLabels[2],
                    contentDescription = actionLabels[2],
                    showLabel = showLabels,
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.MoreHorizontal,
                    label = actionLabels[3],
                    contentDescription = stringResource(R.string.post_scan_more_actions),
                    showLabel = showLabels,
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private const val DetailPdfPageAspectRatio = 0.707f
