package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DocumentMetadataIndicators(
    folderName: String,
    isUnfiled: Boolean,
    unfiledNeedsAttention: Boolean,
    reminder: DocumentReminderUiModel?,
    isFavorite: Boolean,
    isSignedCopy: Boolean,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        DocumentFolderInfo(
            folderName = folderName,
            isUnfiledAttention = isUnfiled && unfiledNeedsAttention
        )
        reminder?.let { DocumentReminderPill(reminder = it) }
        if (isFavorite) {
            DocumentFavoritePill()
        }
        if (isSignedCopy) {
            DocumentSignedPill()
        }
    }
}

/**
 * The date and the page count of one document.
 *
 * The date is the identifying half, so it never loses characters to the page count: when the two
 * do not fit on one line the count moves to a second line instead.
 */
@Composable
internal fun DocumentDateAndPageRow(
    formattedDate: String,
    isDocumentDate: Boolean,
    pageCount: Int,
    allowDateWrap: Boolean,
    modifier: Modifier = Modifier
) {
    val dateText = stringResource(
        if (isDocumentDate) R.string.document_date else R.string.document_added_date,
        formattedDate
    )
    val pageText = pluralStringResource(R.plurals.page_count, pageCount, pageCount)
    val metadataColor = MaterialTheme.colorScheme.onSurfaceVariant
    val metadataStyle = BeamType.cardMeta
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val singleLineText = dateText + DOCUMENT_META_SEPARATOR + pageText
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val staysOnOneLine = remember(singleLineText, metadataStyle, density, constraints.maxWidth) {
            documentMetaFitsOneLine(
                measuredWidthPx = textMeasurer.measure(
                    text = AnnotatedString(singleLineText),
                    style = metadataStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width,
                availableWidthPx = constraints.maxWidth,
                allowDateWrap = allowDateWrap
            )
        }
        if (staysOnOneLine) {
            Text(
                text = singleLineText,
                style = metadataStyle,
                color = metadataColor,
                maxLines = 1
            )
            return@BoxWithConstraints
        }
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
            Text(
                text = dateText,
                style = metadataStyle,
                color = metadataColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pageText,
                style = metadataStyle,
                color = metadataColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Whether the date and the page count share one metadata line.
 *
 * `allowDateWrap` is the large-text path: there the two always stack, because a date that has to
 * wrap must not compete with the count for the same line. An unmeasured width (0) stacks too, so a
 * card that has not been laid out yet never renders a clipped single line.
 */
internal fun documentMetaFitsOneLine(
    measuredWidthPx: Int,
    availableWidthPx: Int,
    allowDateWrap: Boolean
): Boolean = !allowDateWrap && availableWidthPx > 0 && measuredWidthPx <= availableWidthPx

/** Separates the date from the page count on the shared metadata line. */
internal const val DOCUMENT_META_SEPARATOR = " \u00B7 "

/**
 * The folder of one document. Filed documents read as calm information - an icon and a name, no
 * container, because the folder is not a filter the user set. The amber treatment is reserved for
 * `isUnfiledAttention`, which is a document state and keeps its own shape as well as its colour.
 */
@Composable
private fun DocumentFolderInfo(
    folderName: String,
    isUnfiledAttention: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    if (isUnfiledAttention) {
        DocumentMetadataPill(
            leadingIcon = BeamIcons.Folder,
            contentDescription = folderName,
            text = folderName,
            containerColor = palette.warningCont,
            contentColor = palette.warning,
            borderColor = palette.warning.copy(alpha = if (palette.isDark) 0.48f else 0.36f),
            modifier = modifier
        )
        return
    }
    val infoColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.heightIn(min = BeamUi.documentMetadataItemMinHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.Folder,
            contentDescription = null,
            tint = infoColor,
            modifier = Modifier.size(BeamUi.documentChipIcon)
        )
        Spacer(Modifier.width(BeamUi.space4))
        Text(
            text = folderName,
            style = BeamType.caption,
            color = infoColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * The due date of one document. Overdue says so in words beside its colour, and a screen reader
 * hears the state with the full date; a scheduled due date stays the calm compact date.
 */
@Composable
private fun DocumentReminderPill(reminder: DocumentReminderUiModel) {
    val palette = BeamColors.current
    if (reminder.status != ReminderStatus.OVERDUE) {
        DocumentMetadataPill(
            leadingIcon = BeamIcons.Reminder,
            contentDescription = reminder.formattedDueDate,
            text = reminder.compactDueDate,
            containerColor = palette.badgeDeadlineContainer,
            contentColor = palette.badgeDeadlineContent,
            borderColor = palette.borderSoft.copy(alpha = if (palette.isDark) 0.60f else 0.72f)
        )
        return
    }
    val statusLabel = stringResource(R.string.reminder_status_overdue)
    DocumentMetadataPill(
        leadingIcon = BeamIcons.Reminder,
        contentDescription = "$statusLabel, ${reminder.formattedDueDate}",
        text = statusLabel,
        secondaryText = reminder.compactDueDate,
        containerColor = palette.overdueContainer,
        contentColor = palette.overdueContent,
        borderColor = palette.overdueBorder
    )
}

@Composable
private fun DocumentFavoritePill() {
    DocumentMetadataPill(
        leadingIcon = BeamIcons.FavoriteFilled,
        contentDescription = stringResource(R.string.favorites),
        contentColor = BeamColors.current.badgeFavoriteContent
    )
}

@Composable
private fun DocumentSignedPill() {
    val palette = BeamColors.current
    DocumentMetadataPill(
        leadingIcon = BeamIcons.Signature,
        contentDescription = stringResource(R.string.signed_status),
        containerColor = palette.successCont,
        contentColor = palette.onSuccessCont
    )
}

@Composable
private fun DocumentMetadataPill(
    leadingIcon: ImageVector,
    contentDescription: String,
    text: String? = null,
    secondaryText: String? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = BeamColors.current.documentPillContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color? = BeamColors.current.documentPillBorder
) {
    val pillDescription = contentDescription
    Surface(
        modifier = modifier
            .heightIn(min = BeamUi.documentMetadataItemMinHeight)
            .semantics { this.contentDescription = pillDescription },
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = borderColor?.let { BorderStroke(BeamUi.borderHairline, it) }
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.space8,
                vertical = BeamUi.compactPillPaddingVertical
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(BeamUi.documentChipIcon)
            )
            if (text != null && secondaryText != null) {
                Spacer(Modifier.width(BeamUi.space4))
                PillLabelAndValue(label = text, value = secondaryText)
            } else if (text != null) {
                Spacer(Modifier.width(BeamUi.space4))
                Text(
                    text = text,
                    style = BeamType.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * A label and its value inside one pill, e.g. `Po terminie · 31.08`.
 *
 * Neither half may be lost to an ellipsis - the label is the state, the value the date - so when
 * the pair does not fit on one line the value moves under the label, the way
 * [DocumentDateAndPageRow] moves the page count.
 */
@Composable
private fun PillLabelAndValue(label: String, value: String) {
    val style = BeamType.caption
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val singleLineText = label + DOCUMENT_META_SEPARATOR + value
    BoxWithConstraints {
        val staysOnOneLine = remember(singleLineText, style, density, constraints.maxWidth) {
            documentMetaFitsOneLine(
                measuredWidthPx = textMeasurer.measure(
                    text = AnnotatedString(singleLineText),
                    style = style,
                    maxLines = 1,
                    softWrap = false
                ).size.width,
                availableWidthPx = constraints.maxWidth,
                allowDateWrap = false
            )
        }
        if (staysOnOneLine) {
            Text(text = singleLineText, style = style, maxLines = 1, softWrap = false)
            return@BoxWithConstraints
        }
        Column {
            Text(text = label, style = style)
            Text(text = value, style = style)
        }
    }
}

internal fun DocumentUiModel.isUnfiledAttentionState(
    nowMillis: Long = System.currentTimeMillis()
): Boolean =
    folderId == null &&
        createdAtMillis > 0L &&
        nowMillis - createdAtMillis >= UNFILED_ATTENTION_THRESHOLD_MILLIS

private const val UNFILED_ATTENTION_THRESHOLD_DAYS = 3L
private const val UNFILED_ATTENTION_THRESHOLD_MILLIS =
    UNFILED_ATTENTION_THRESHOLD_DAYS * 24L * 60L * 60L * 1000L
