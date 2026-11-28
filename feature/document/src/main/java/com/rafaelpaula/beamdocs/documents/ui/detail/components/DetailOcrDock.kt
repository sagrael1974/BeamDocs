package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrTextViewerActions
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrTextViewerContent
import com.rafaelpaula.beamdocs.documents.ui.contract.OcrTextViewerSheetContent
import com.rafaelpaula.beamdocs.documents.ui.contract.ocrTextViewerChrome
import com.rafaelpaula.beamdocs.documents.ui.detail.detailOcrPreviewColor
import com.rafaelpaula.beamdocs.documents.ui.detail.detailOcrPreviewCompactLabel

/**
 * The open/transitioning OCR sheet only. The collapsed dock is no longer part of
 * this overlay: it lives in the Detail layout as [DetailCollapsedOcrDock], which
 * keeps a single OCR hit target while the sheet slides.
 */
@Composable
internal fun DetailOcrBottomPanel(
    document: DocumentDetailUiModel,
    text: String?,
    dragHandleModifier: Modifier,
    bodyNestedScrollConnection: NestedScrollConnection,
    onCopyAll: (String) -> Unit,
    onShareText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DetailOcrDragAffordanceHeight)
                .then(dragHandleModifier),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .width(DetailOcrDragHandleWidth)
                    .height(DetailOcrDragHandleHeight),
                shape = RoundedCornerShape(BeamRadius.pill),
                color = palette.textMuted.copy(alpha = if (palette.isDark) 0.68f else 0.48f),
                contentColor = palette.textMuted
            ) {}
        }
        HorizontalDivider(
            thickness = BeamUi.borderHairline,
            color = palette.borderSoft.copy(alpha = if (palette.isDark) 0.74f else 0.84f)
        )
        OcrTextViewerSheetContent(
            content = OcrTextViewerContent(
                title = stringResource(R.string.ocr_text_title),
                text = text,
                ocrStatus = document.ocrStatus,
                layoutJson = document.ocrLayoutJson,
                pageLayout = document.ocrPageLayout
            ),
            actions = OcrTextViewerActions(
                canShare = true,
                onCopyAll = onCopyAll,
                onShareText = onShareText
            ),
            chrome = ocrTextViewerChrome(
                copyLabel = stringResource(R.string.ocr_text_copy_all),
                shareLabel = stringResource(R.string.ocr_text_share_text),
                includeNavigationBarPadding = true,
                bodyNestedScrollConnection = bodyNestedScrollConnection
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

/**
 * Collapsed OCR dock in the Detail layout. It reserves a slot between the
 * preview and the control panel and shows the OCR chip. The chip fades in and
 * only becomes clickable once [interactive] is true — i.e. the sheet has settled
 * at Collapsed — so it never competes with the sliding sheet's drag handle.
 */
@Composable
internal fun DetailCollapsedOcrDock(
    document: DocumentDetailUiModel,
    interactive: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dockAlpha by animateFloatAsState(
        targetValue = if (interactive) 1f else 0f,
        label = "collapsedOcrDockAlpha"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(rememberDetailBottomChrome().ocrDockSlotHeight),
        contentAlignment = Alignment.Center
    ) {
        DetailOcrActionChip(
            document = document,
            onClick = onClick,
            enabled = interactive,
            focusRequester = focusRequester,
            modifier = Modifier
                .widthIn(max = DetailOcrChipMaxWidth)
                .alpha(dockAlpha)
        )
    }
}

@Composable
private fun DetailOcrActionChip(
    document: DocumentDetailUiModel,
    onClick: () -> Unit,
    enabled: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val label = detailOcrActionLabel(document)
    val iconColor = detailOcrPreviewColor(document.ocrStatus, palette)
    // No outline: the tonal fill alone marks the action, so it reads as part of the
    // tools below rather than as a second framed control over the page. The visible
    // label may wrap at large text; the dock slot reserves two lines for it.
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = DetailPreviewStatusChipHeight)
            .focusRequester(focusRequester)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
            },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space10, vertical = DetailOcrChipVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space6)
        ) {
            Icon(
                imageVector = BeamIcons.Ocr,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Text(
                text = label,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelMedium,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = DetailOcrChipMaxLines,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = BeamIcons.ChevronUp,
                contentDescription = null,
                tint = palette.textSub,
                modifier = Modifier.size(BeamUi.iconSm)
            )
        }
    }
}

/**
 * One label for the eye and for TalkBack. Only recognized text offers "Show text",
 * with the word count when there is text to count; every other status keeps its
 * own message, so the chip never promises text that is not there.
 */
@Composable
private fun detailOcrActionLabel(document: DocumentDetailUiModel): String {
    if (document.ocrStatus != OcrStatus.DONE) {
        return stringResource(detailOcrPreviewCompactLabel(document.ocrStatus))
    }
    val action = stringResource(R.string.ocr_text_show)
    val wordCount = document.extractedText.wordCountOrNull() ?: return action
    // A no-break space keeps the separator on the action's line when the label wraps.
    return action + "\u00A0\u00B7 " + pluralStringResource(R.plurals.ocr_word_count, wordCount, wordCount)
}

private fun String?.wordCountOrNull(): Int? =
    this
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.split(Regex("\\s+"))
        ?.size

private val DetailOcrDragAffordanceHeight = 18.dp
private val DetailOcrDragHandleHeight = 4.dp
private val DetailOcrDragHandleWidth = 40.dp
private val DetailOcrChipMaxWidth = 260.dp
private val DetailPreviewStatusChipHeight = 32.dp
