package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDayFormat
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGap
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay

/**
 * The one renderer for every saved-document list heading: a plain, non-sticky semantic heading that
 * wraps rather than truncates. Its words follow the current configuration, so a language change
 * relabels it in place while the row keeps its key.
 */
@Composable
internal fun DocumentListGroupHeader(
    header: DocumentListItem.Header,
    modifier: Modifier = Modifier
) {
    Text(
        text = documentListHeaderLabel(header),
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() },
        style = BeamType.documentListDayHeading,
        color = if (header.isCurrentDay) BeamColors.current.textPrimary else BeamColors.current.textSub
    )
}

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
private fun documentListHeaderLabel(header: DocumentListItem.Header): String = when (header) {
    is DocumentListItem.DateAddedHeader -> when (header.relativeDay) {
        DocumentListRelativeDay.Today -> stringResource(R.string.document_list_today)
        DocumentListRelativeDay.Yesterday -> stringResource(R.string.document_list_yesterday)
        DocumentListRelativeDay.CurrentYear -> {
            val locale = LocalConfiguration.current.locales[0]
            remember(header.day, locale) { DocumentDayFormat.formatWithinYear(header.day, locale) }
        }
        DocumentListRelativeDay.FullDate -> {
            val locale = LocalConfiguration.current.locales[0]
            remember(header.day, locale) { DocumentDayFormat.format(header.day, locale) }
        }
    }
    DocumentListItem.UndatedDocumentDateHeader -> stringResource(R.string.sort_group_without_document_date)
}
