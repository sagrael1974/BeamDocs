package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import coil3.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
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
    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        // The placeholder takes the arrangement the loaded workspace will take, so
        // the document does not arrive as a jump from a stacked to a side layout.
        DetailWorkspaceFrame(
            layout = rememberDetailWorkspaceLayout(),
            preview = { previewModifier ->
                DetailOpeningPreview(thumbnailUri = thumbnailUri, modifier = previewModifier)
            },
            dock = {
                DetailDockStack {
                    Spacer(Modifier.height(rememberDetailBottomChrome().ocrDockSlotHeight))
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
        )
    }
}

/**
 * The skeleton stands in for the shared preview, so it reads its colours and
 * spacing from the same contract - otherwise the real surface arrives as a jump
 * in colour and page size.
 */
@Composable
private fun DetailOpeningPreview(
    thumbnailUri: String?,
    modifier: Modifier
) {
    val palette = BeamColors.current
    PdfWorkspaceTrayBox(
        pageLayout = PdfWorkspacePageLayout.Horizontal,
        modifier = modifier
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
                    shape = PdfWorkspaceMetrics.pageShape,
                    color = pdfPageSurfaceColor(),
                    contentColor = palette.textSub
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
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
}

@Composable
private fun DetailOpeningControlPanelPlaceholder(
    modifier: Modifier = Modifier
) {
    val chrome = rememberDetailBottomChrome()
    val actionLabels = detailRailActionLabels()
    DetailDockCapsule(
        rowsHeight = chrome.railHeight,
        twoRows = chrome.dockLayout != BeamLabelledBarLayout.SingleRow,
        modifier = modifier.clearAndSetSemantics { }
    ) {
        DetailRailRows(
            entries = listOf(
                DetailRailActionEntry(
                    spec = DetailRailActionSpec(
                        icon = BeamIcons.Share,
                        label = actionLabels[0],
                        contentDescription = stringResource(R.string.cd_share_document),
                        enabled = false,
                        emphasized = true
                    )
                ),
                DetailRailActionEntry(
                    spec = DetailRailActionSpec(
                        icon = BeamIcons.Signature,
                        label = actionLabels[1],
                        contentDescription = stringResource(R.string.fill_sign_title),
                        enabled = false
                    )
                ),
                DetailRailActionEntry(
                    spec = DetailRailActionSpec(
                        icon = BeamIcons.Reminder,
                        label = actionLabels[2],
                        contentDescription = actionLabels[2],
                        enabled = false
                    )
                ),
                DetailRailActionEntry(
                    spec = DetailRailActionSpec(
                        icon = BeamIcons.MoreHorizontal,
                        label = actionLabels[3],
                        contentDescription = stringResource(R.string.post_scan_more_actions),
                        enabled = false
                    )
                )
            ),
            layout = chrome.dockLayout
        )
    }
}

private const val DetailPdfPageAspectRatio = 0.707f
