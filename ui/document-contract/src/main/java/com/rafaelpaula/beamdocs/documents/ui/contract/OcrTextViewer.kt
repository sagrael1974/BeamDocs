package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayout

/**
 * What the recognized-text viewer shows. Plain data: the caller resolves the
 * document once and the viewer never reaches back for it.
 */
data class OcrTextViewerContent(
    val title: String,
    val text: String?,
    val ocrStatus: OcrStatus?,
    val layoutJson: String? = null,
    /** The displayed page order the coverage notice is labelled with (page tools R3c). */
    val pageLayout: CommittedPageLayout = CommittedPageLayout.Source
)

/**
 * What the viewer can do with that text. [canShare] describes whether the host
 * serves [onShareText], so the toolbar decides what to render from one object
 * instead of from parallel flags.
 */
data class OcrTextViewerActions(
    val canShare: Boolean,
    val onCopyAll: (String) -> Unit,
    val onShareText: (String) -> Unit
)

/**
 * How the host wants the viewer to sit inside it: the action labels it prefers
 * and the scroll and inset handling the surrounding sheet needs. Built by
 * [ocrTextViewerChrome] so the default labels stay in one place.
 */
data class OcrTextViewerChrome(
    val copyLabel: String,
    val shareLabel: String,
    val includeNavigationBarPadding: Boolean = false,
    val bodyNestedScrollConnection: NestedScrollConnection? = null
)

@Composable
fun ocrTextViewerChrome(
    copyLabel: String = stringResource(R.string.document_text_panel_copy),
    shareLabel: String = stringResource(R.string.share),
    includeNavigationBarPadding: Boolean = false,
    bodyNestedScrollConnection: NestedScrollConnection? = null
): OcrTextViewerChrome = OcrTextViewerChrome(
    copyLabel = copyLabel,
    shareLabel = shareLabel,
    includeNavigationBarPadding = includeNavigationBarPadding,
    bodyNestedScrollConnection = bodyNestedScrollConnection
)

/**
 * The recognized-text viewer as a sheet body. The only entry point: the Detail
 * dock hosts it inside its own sheet. What it renders, copies and shares is one
 * [OcrViewerText].
 */
@Composable
fun OcrTextViewerSheetContent(
    content: OcrTextViewerContent,
    actions: OcrTextViewerActions,
    modifier: Modifier = Modifier,
    chrome: OcrTextViewerChrome = ocrTextViewerChrome()
) {
    DocumentTextPanel(
        content = content,
        actions = actions,
        chrome = chrome,
        modifier = modifier
    )
}

@Composable
private fun DocumentTextPanel(
    content: OcrTextViewerContent,
    actions: OcrTextViewerActions,
    chrome: OcrTextViewerChrome,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    // Decoding the layout and detecting entities walks the whole document, so the one text the
    // viewer renders, copies and shares is prepared on the default dispatcher instead of during
    // composition. Changing document or layout cancels the preparation in flight, and the text
    // already on screen stays until its replacement is ready, so an unrelated metadata update
    // neither blanks the panel nor drops the selection. A null value means "still preparing";
    // having nothing to prepare is known on the main thread, so an empty or failed recognition
    // still explains itself in the first frame. The prepared text keeps the JSON it came from, so
    // its coverage is labelled only with the layout of that same JSON ([chooseOcrCoverageNotice]).
    val nothingToPrepare = if (content.text.isNullOrBlank() && content.layoutJson.isNullOrBlank()) {
        content.layoutJson to OcrViewerText.EMPTY
    } else {
        null
    }
    val viewerText: Pair<String?, OcrViewerText>? by produceState(
        initialValue = nothingToPrepare,
        key1 = content.text,
        key2 = content.layoutJson
    ) {
        val layoutJson = content.layoutJson
        value = layoutJson to withContext(Dispatchers.Default) {
            OcrViewerText.prepare(text = content.text, layoutJson = layoutJson)
        }
    }
    val preparedText = viewerText?.second
    val lastMatchingNotice = remember { arrayOfNulls<OcrCoverageNotice>(1) }
    val coverageNotice = chooseOcrCoverageNotice(
        viewerText?.first, preparedText?.coverage, content.layoutJson, content.pageLayout, lastMatchingNotice[0]
    )
    SideEffect { lastMatchingNotice[0] = coverageNotice }
    val wordCountText = if (preparedText != null) {
        pluralStringResource(R.plurals.ocr_word_count, preparedText.wordCount, preparedText.wordCount)
    } else {
        null
    }
    val substatus = ocrViewerSubstatus(content.ocrStatus, wordCountText)
    val isRefreshing = content.ocrStatus == OcrStatus.PENDING ||
        content.ocrStatus == OcrStatus.PROCESSING

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = BeamUi.space16)
            .padding(bottom = BeamUi.space4)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            DocumentTextPanelHeader(
                modifier = Modifier.padding(horizontal = BeamUi.space20),
                title = content.title,
                substatus = substatus,
                ocrStatus = content.ocrStatus,
                palette = palette
            )

            if (content.ocrStatus == OcrStatus.DONE) {
                coverageNotice?.let { notice ->
                    OcrCoverageNoticeView(
                        notice = notice,
                        palette = palette,
                        modifier = Modifier.padding(horizontal = BeamUi.space20)
                    )
                }
            }

            OcrRecognizedTextSurface(
                viewerText = preparedText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .weight(1f, fill = true),
                textColor = palette.textSub,
                highlightColor = palette.secondary.copy(alpha = 0.18f),
                palette = palette,
                isRefreshing = isRefreshing,
                ocrStatus = content.ocrStatus,
                bodyNestedScrollConnection = chrome.bodyNestedScrollConnection
            )
        }

        Spacer(modifier = Modifier.height(BeamUi.space20))

        DocumentTextActionToolbar(
            plainText = preparedText?.plainText.orEmpty(),
            palette = palette,
            actions = actions,
            chrome = chrome,
            modifier = if (chrome.includeNavigationBarPadding) {
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            } else {
                Modifier.fillMaxWidth()
            }
        )
    }
}

@Composable
private fun DocumentTextPanelHeader(
    modifier: Modifier = Modifier,
    title: String,
    substatus: String,
    ocrStatus: OcrStatus?,
    palette: PostScanPalette
) {
    val isRecognized = ocrStatus == OcrStatus.DONE
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isRecognized) {
            Text(
                text = substatus,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (ocrStatus != null) {
            OcrStatusPill(status = ocrStatus)
        }
    }
    if (!isRecognized) {
        Text(
            text = substatus,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DocumentTextActionToolbar(
    plainText: String,
    palette: PostScanPalette,
    actions: OcrTextViewerActions,
    chrome: OcrTextViewerChrome,
    modifier: Modifier = Modifier
) {
    val hasText = plainText.isNotBlank()
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
        contentColor = palette.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = BeamUi.space20),
                thickness = BeamUi.borderHairline,
                color = palette.borderSoft.copy(alpha = 0.7f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.bottomNavShellHeight)
                    .padding(horizontal = BeamUi.space20),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DocumentTextActionButton(
                    modifier = Modifier.weight(1f),
                    icon = BeamIcons.Copy,
                    label = chrome.copyLabel,
                    onClick = { actions.onCopyAll(plainText) },
                    enabled = hasText
                )
                if (actions.canShare) {
                    DocumentTextActionButton(
                        modifier = Modifier.weight(1f),
                        icon = BeamIcons.Share,
                        label = chrome.shareLabel,
                        onClick = { actions.onShareText(plainText) },
                        enabled = hasText
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentTextActionButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean
) {
    TextButton(
        modifier = modifier.heightIn(min = BeamUi.bottomNavItemHeight),
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = BeamUi.space4, vertical = BeamUi.space4)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Text(
                text = label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun ocrViewerSubstatus(
    ocrStatus: OcrStatus?,
    wordCountText: String?
): String {
    val statusText = when (ocrStatus) {
        OcrStatus.DONE -> null
        OcrStatus.PENDING,
        OcrStatus.PROCESSING -> stringResource(R.string.detail_meta_ocr_running)
        OcrStatus.FAILED -> stringResource(R.string.detail_meta_ocr_failed)
        OcrStatus.NO_TEXT,
        OcrStatus.NONE -> stringResource(R.string.detail_meta_no_text)
        null -> null
    }
    return statusText ?: wordCountText.orEmpty()
}
