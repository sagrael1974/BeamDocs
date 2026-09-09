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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceMetrics
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceTrayBox
import com.rafaelpaula.beamdocs.pdf.ui.viewer.pdfPageSurfaceColor
import com.rafaelpaula.beamdocs.pdf.ui.viewer.pdfWorkspaceTrayColor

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
            // The skeleton stands in for the shared preview, so it reads its
            // colours and spacing from the same contract - otherwise the real
            // surface arrives as a jump in colour and page size.
            PdfWorkspaceTrayBox(
                pageLayout = PdfWorkspacePageLayout.Horizontal,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .weight(1f)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(PdfWorkspaceMetrics.trayCornerRadius),
                    color = pdfWorkspaceTrayColor(),
                    contentColor = palette.text
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(PdfWorkspaceMetrics.pageContentPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(DetailPdfPageAspectRatio),
                            shape = RoundedCornerShape(BeamRadius.md),
                            color = pdfPageSurfaceColor(),
                            contentColor = palette.textSub
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(PdfWorkspaceMetrics.pageInnerPadding),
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
    val actionLabels = detailRailActionLabels()
    val actionLabelWidths = rememberDetailRailLabelWidths(actionLabels)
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
                    spec = DetailRailActionSpec(
                        icon = BeamIcons.Share,
                        label = actionLabels[0],
                        contentDescription = stringResource(R.string.cd_share_document),
                        showLabel = showLabels,
                        enabled = false
                    ),
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    spec = DetailRailActionSpec(
                        icon = BeamIcons.Signature,
                        label = actionLabels[1],
                        contentDescription = stringResource(R.string.sign_document_action),
                        showLabel = showLabels,
                        enabled = false
                    ),
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    spec = DetailRailActionSpec(
                        icon = BeamIcons.Reminder,
                        label = actionLabels[2],
                        contentDescription = actionLabels[2],
                        showLabel = showLabels,
                        enabled = false
                    ),
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    spec = DetailRailActionSpec(
                        icon = BeamIcons.MoreHorizontal,
                        label = actionLabels[3],
                        contentDescription = stringResource(R.string.post_scan_more_actions),
                        showLabel = showLabels,
                        enabled = false
                    ),
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private const val DetailPdfPageAspectRatio = 0.707f
