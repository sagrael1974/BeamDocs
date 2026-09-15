package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSubsectionHeader
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDayFormat
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay

/**
 * The one renderer for every saved-document list heading: a plain, wrapping, non-sticky semantic
 * heading. Its words follow the current configuration, so a language change relabels it in place
 * while the row keeps its key.
 */
@Composable
internal fun DocumentListGroupHeader(
    header: DocumentListItem.Header,
    modifier: Modifier = Modifier
) {
    BeamSubsectionHeader(
        title = documentListHeaderLabel(header),
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() }
    )
}

@Composable
private fun documentListHeaderLabel(header: DocumentListItem.Header): String = when (header) {
    is DocumentListItem.DateAddedHeader -> when (header.relativeDay) {
        DocumentListRelativeDay.Today -> stringResource(R.string.document_list_today)
        DocumentListRelativeDay.Yesterday -> stringResource(R.string.document_list_yesterday)
        DocumentListRelativeDay.FullDate -> {
            val locale = LocalConfiguration.current.locales[0]
            remember(header.day, locale) { DocumentDayFormat.format(header.day, locale) }
        }
    }
    DocumentListItem.UndatedDocumentDateHeader -> stringResource(R.string.sort_group_without_document_date)
}
