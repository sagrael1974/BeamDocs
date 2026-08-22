package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.sheets.PostScanOverflowMenu

/** The review's top bar. The overflow menu only exists once the document loaded. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanReviewTopBar(
    showActions: Boolean,
    onBack: () -> Unit,
    onAddReminder: () -> Unit,
    onPrint: () -> Unit,
    onDocumentInfo: () -> Unit,
    onDiscard: () -> Unit
) {
    val palette = postScanPalette()
    TopAppBar(
        title = { Text(stringResource(R.string.post_scan_review_short_title)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = BeamIcons.Back,
                    contentDescription = stringResource(R.string.cd_back_button)
                )
            }
        },
        actions = {
            if (showActions) {
                PostScanOverflowMenu(
                    onAddReminder = onAddReminder,
                    onPrint = onPrint,
                    onDocumentInfo = onDocumentInfo,
                    onDiscard = onDiscard
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = palette.bg,
            titleContentColor = palette.text,
            navigationIconContentColor = palette.text
        )
    )
}

/**
 * The sticky Save bar is scaffold content, not `bottomBar`, so the Scaffold
 * cannot offset the snackbar for it. Reserve the bar's height here so a message
 * never covers Save / Discard or the trust line above them.
 */
@Composable
internal fun PostScanReviewSnackbarHost(
    hostState: SnackbarHostState,
    reserveBottomBar: Boolean
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        SnackbarHost(
            hostState = hostState,
            modifier = if (reserveBottomBar) {
                Modifier.padding(bottom = postScanBottomBarHeight(policy))
            } else {
                Modifier
            }
        )
    }
}
