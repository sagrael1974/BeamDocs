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
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * The review's top bar: back and the name the review would save. There is no
 * overflow — every action it used to hold either has a row on the screen or
 * belongs to Detail, on a document that exists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostScanReviewTopBar(
    recognizedName: String?,
    onBack: () -> Unit
) {
    val palette = postScanPalette()
    TopAppBar(
        title = {
            Text(
                text = recognizedName ?: stringResource(R.string.post_scan_review_short_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = BeamIcons.Back,
                    contentDescription = stringResource(R.string.cd_back_button)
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
 * The name the review would save right now — the draft, or the document's own
 * name before anything was applied.
 *
 * Deliberately *not* a place for an unapplied Smart suggestion: showing a
 * recognized-but-unapplied name here made the screen promise a rename that Save
 * never performed. A suggestion is offered by the Smart strip, and only becomes
 * the title once it has actually been applied to the draft — which the name row
 * of the details card now shows directly.
 */
internal fun postScanReviewTopBarTitle(
    draftName: String?,
    baselineName: String?
): String? = draftName.cleanTopBarTitle() ?: baselineName.cleanTopBarTitle()

private fun String?.cleanTopBarTitle(): String? =
    this?.trim()?.takeIf { it.isNotEmpty() }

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
