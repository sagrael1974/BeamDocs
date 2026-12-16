package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.rafaelpaula.beamdocs.core.ui.R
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
    // still explains itself in the first frame. The prepared text keeps the JSON it came from.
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
    val coverageNotice =
        rememberOcrCoverageNotice(viewerText?.first, preparedText?.coverage, content.layoutJson, content.pageLayout)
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
            .padding(top = BeamUi.space4)
            .padding(bottom = BeamUi.space24)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            DocumentTextPanelHeader(
                modifier = Modifier.padding(horizontal = BeamUi.space24),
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
                        modifier = Modifier.padding(horizontal = BeamUi.space16)
                    )
                }
            }

            OcrRecognizedTextSurface(
                viewerText = preparedText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space16)
                    .weight(1f, fill = true),
                textColor = palette.text,
                highlightStyle = SpanStyle(
                    background = palette.primaryCont,
                    color = palette.onPrimaryCont,
                    fontWeight = FontWeight.Bold
                ),
                palette = palette,
                isRefreshing = isRefreshing,
                ocrStatus = content.ocrStatus,
                bodyNestedScrollConnection = chrome.bodyNestedScrollConnection
            )
        }

        DocumentTextActionToolbar(
            plainText = preparedText?.plainText.orEmpty(),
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
