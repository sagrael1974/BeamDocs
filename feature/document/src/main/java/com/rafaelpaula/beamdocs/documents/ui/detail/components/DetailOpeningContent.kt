package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceOpeningPage
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceTrayBox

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
 * The skeleton stands in for the shared preview, so it is drawn by the same contract: the board's
 * page of reading Detail on its transparent tray at the top of the budget, at the loaded page's
 * bounds (podglad-b P5, P5-AC1; fixes 2026-12-16) -
 * otherwise the real surface arrives as a jump in colour and page size.
 */
@Composable
private fun DetailOpeningPreview(
    thumbnailUri: String?,
    modifier: Modifier
) {
    val appearance = detailPreviewAppearance(editing = false)
    PdfWorkspaceTrayBox(
        pageLayout = PdfWorkspacePageLayout.Horizontal,
        appearance = appearance,
        modifier = modifier
    ) {
        PdfWorkspaceOpeningPage(thumbnailUri = thumbnailUri, appearance = appearance)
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
