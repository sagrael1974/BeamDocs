package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentRowStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDayFormat
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGap
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay
import java.util.Locale

/**
 * The one renderer for every saved-document list heading: a plain, non-sticky semantic heading that
 * wraps rather than truncates. Its words follow the current configuration, so a language change
 * relabels it in place while the row keeps its key.
 *
 * Today and Yesterday name their weekday after a slash, `Heute / Donnerstag`; the slash and the
 * weekday read in the secondary colour. A screen reader hears `Heute, Donnerstag`, not the slash.
 */
@Composable
internal fun DocumentListGroupHeader(
    header: DocumentListItem.Header,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val label = documentListHeaderLabel(header)
    val text = buildAnnotatedString {
        append(label.primary)
        label.weekday?.let { weekday ->
            withStyle(SpanStyle(color = palette.textSub)) {
                append(DAY_HEADING_SEPARATOR)
                append(weekday)
            }
        }
    }
    Text(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            // Under a card style the text starts inside the cards' start edge; a row style adds nothing.
            .padding(start = BeamDocumentRowStyle.current().headingInset)
            .semantics {
                heading()
                label.weekday?.let { contentDescription = "${label.primary}, $it" }
            },
        style = BeamType.documentListDayHeading,
        color = if (header.isCurrentDay) palette.textPrimary else palette.textSub
    )
}

/** A heading's words: the day itself and, for Today and Yesterday, its weekday. */
internal data class DocumentListHeaderLabel(val primary: String, val weekday: String? = null)

/** A typographic mark between the day and its weekday, not a translated word. */
internal const val DAY_HEADING_SEPARATOR = " / "

/**
 * Today and Yesterday read in the primary text colour so the newest groups are easy to find; every
 * older date and the "no document date" group keep the secondary colour. Size and weight stay shared.
 */
internal val DocumentListItem.Header.isCurrentDay: Boolean
    get() = this is DocumentListItem.DateAddedHeader &&
        (relativeDay == DocumentListRelativeDay.Today || relativeDay == DocumentListRelativeDay.Yesterday)

/** The space above a list row. The rows of every saved-document list read this one rhythm. */
internal val DocumentListGap.spacing: Dp
    get() = when (this) {
        DocumentListGap.None -> Dp(0f)
        // Rows of one group touch; the separator in HomeDocumentCard divides them.
        DocumentListGap.BetweenRows -> Dp(0f)
        DocumentListGap.HeaderToCard -> BeamUi.space8
        DocumentListGap.BeforeGroup -> BeamUi.space16
    }

@Composable
internal fun documentListHeaderLabel(header: DocumentListItem.Header): DocumentListHeaderLabel {
    val locale = LocalConfiguration.current.locales[0]
    val today = stringResource(R.string.document_list_today)
    val yesterday = stringResource(R.string.document_list_yesterday)
    val undated = stringResource(R.string.sort_group_without_document_date)
    return remember(header, locale, today, yesterday, undated) {
        documentListHeaderLabel(header, locale, today = today, yesterday = yesterday, undated = undated)
    }
}

/** The words of [header] in [locale]; the three labels are the already-resolved string resources. */
internal fun documentListHeaderLabel(
    header: DocumentListItem.Header,
    locale: Locale,
    today: String,
    yesterday: String,
    undated: String
): DocumentListHeaderLabel = when (header) {
    is DocumentListItem.DateAddedHeader -> when (header.relativeDay) {
        DocumentListRelativeDay.Today ->
            DocumentListHeaderLabel(today, DocumentDayFormat.weekday(header.day, locale))
        DocumentListRelativeDay.Yesterday ->
            DocumentListHeaderLabel(yesterday, DocumentDayFormat.weekday(header.day, locale))
        DocumentListRelativeDay.CurrentYear ->
            DocumentListHeaderLabel(DocumentDayFormat.formatWithinYear(header.day, locale))
        DocumentListRelativeDay.FullDate -> DocumentListHeaderLabel(DocumentDayFormat.format(header.day, locale))
    }
    DocumentListItem.UndatedDocumentDateHeader -> DocumentListHeaderLabel(undated)
}
