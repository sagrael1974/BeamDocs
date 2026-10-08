package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOpeningContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.ProvideDetailLayoutMetrics
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun DocumentDetailOpeningShell(
    thumbnailHandoff: DocumentThumbnailHandoff?,
    onShellPlaced: () -> Unit,
    onShellFirstDraw: () -> Unit,
    onPreviewArtifactShown: (String) -> Unit,
    onOpeningControlPanelFirstDraw: () -> Unit,
    onNavigateBack: () -> Unit
) = ProvideDetailLayoutMetrics {
    val palette = postScanPalette()
    val openingThumbnailUri = thumbnailHandoff?.thumbnailUri
    // The chrome moves with the screen for the whole slide in and out; it never
    // fades on its own.
    Scaffold(
        modifier = Modifier.documentWorkspaceTelemetry(
            onPlaced = onShellPlaced,
            onFirstDraw = {
                onShellFirstDraw()
                onPreviewArtifactShown(
                    if (openingThumbnailUri != null) "thumbnail" else "placeholder"
                )
            }
        ),
        containerColor = palette.bg,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.detail_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            BeamIcons.Back,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg,
                    navigationIconContentColor = palette.text,
                    actionIconContentColor = palette.text
                )
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        DetailOpeningContent(
            thumbnailUri = openingThumbnailUri,
            detailChromeAlpha = 1f,
            onOpeningControlPanelFirstDraw = onOpeningControlPanelFirstDraw,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}
