package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPill
import com.rafaelpaula.beamdocs.core.ui.components.TopActionPillAction
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/** Which flow a review belongs to, for its title (scope R5). */
enum class PostScanReviewSource { Scan, Import, Unknown }

/**
 * The one choice of the review's title (`postscan-b-screen`, R5 / B9): a scan reads "Sprawdź skan",
 * a PDF import keeps "Sprawdź dokument", and a review whose source is not known yet (the live review
 * before its document loads, a recovery screen without a session, a curtain without a preparing
 * source) the same neutral title as an import.
 */
@StringRes
fun postScanTitleRes(source: PostScanReviewSource): Int = when (source) {
    PostScanReviewSource.Scan -> R.string.post_scan_review_scan_title
    PostScanReviewSource.Import,
    PostScanReviewSource.Unknown -> R.string.post_scan_review_short_title
}

/** Test tags of the review's parts, for the instrumented tests. */
internal object PostScanReviewTestTags {
    const val Header = "post_scan_header"
    const val Title = "post_scan_title"
    const val NameField = "post_scan_name_field"
    const val NameLabel = "post_scan_name_label"
    const val NameCard = "post_scan_name_card"
    const val Preview = "post_scan_preview"
    const val FolderCard = "post_scan_folder_card"
    const val FolderSquircle = "post_scan_folder_squircle"
    const val FolderChevron = "post_scan_folder_chevron"
    const val SmartCard = "post_scan_smart_card"
    const val ImportNote = "post_scan_import_note"
    const val Form = "post_scan_form"
    const val SaveBar = "post_scan_save_bar"
    const val SaveAction = "post_scan_save_action"
    const val DiscardAction = "post_scan_discard_action"
}

/**
 * The review's header (`postscan-b-screen`, board row 2-3): round Back on `surface` drawn as the
 * Dokumenty header draws its buttons ([TopActionPill]), then the title in `headlineLarge`, which may
 * wrap to two lines and is never shortened (B6). It stays neutral: the editable document name
 * belongs in the form, so it is never repeated here. The live review, the recovery screen and the
 * handoff curtain all draw this one header, so the curtain cannot drift from the review.
 */
@Composable
internal fun PostScanReviewHeader(
    title: String,
    onBack: () -> Unit
) {
    val palette = postScanPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.bg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = BeamUi.space12, end = BeamUi.space16, top = BeamUi.space20, bottom = BeamUi.space8)
            .heightIn(min = BeamRootControls.roundButtonSize)
            .testTag(PostScanReviewTestTags.Header),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        TopActionPill(
            actions = listOf(
                TopActionPillAction(
                    icon = BeamIcons.Back,
                    contentDescription = stringResource(R.string.cd_back_button),
                    onClick = onBack
                )
            )
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = palette.text,
            modifier = Modifier
                .weight(1f)
                .testTag(PostScanReviewTestTags.Title)
                .semantics { heading() }
        )
    }
}

/**
 * The sticky Save bar is scaffold content, not `bottomBar`, so the Scaffold
 * cannot offset the snackbar for it. [bottomReserve] is the bar's measured
 * height, so a message never covers Save / Discard.
 */
@Composable
internal fun PostScanReviewSnackbarHost(
    hostState: SnackbarHostState,
    bottomReserve: Dp
) {
    BeamSnackbarHost(
        hostState = hostState,
        modifier = Modifier.padding(bottom = bottomReserve)
    )
}
