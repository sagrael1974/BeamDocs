package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchRange
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchMatch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDayFormat
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentCardDate
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay
import java.util.Locale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentRowStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.documentFolderToneOf
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/**
 * The text column beside a card's thumbnail: the name, the folder and the page count, then the
 * statuses. Everything but the thumbnail starts at this column's edge, so nothing else ever sits
 * under the thumbnail. The favorite star ends the folder line, so it takes no width from the name,
 * covers nothing on the page and needs no line of its own. Under a card style the folder is a badge
 * in its tone, left out where [presentation] scopes the list to one folder; a row keeps its neutral
 * folder label on every surface.
 */
@Composable
internal fun DocumentCardHeadline(
    document: DocumentUiModel,
    reminder: DocumentReminderUiModel?,
    showFavoriteMarker: Boolean,
    presentation: DocumentCardPresentation,
    date: DocumentCardDate? = null,
    searchMatch: DocumentSearchMatch? = null,
    modifier: Modifier = Modifier
) {
    val folderName = document.folderName ?: stringResource(R.string.unfiled_documents)
    val dateText = date?.let { documentCardDateText(it) }
    Column(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            DocumentCardTitle(title = document.listTitle, highlights = searchMatch?.titleHighlights.orEmpty())
            searchMatch?.textLine?.let { line -> DocumentCardTextMatchLine(line = line) }
            if (BeamDocumentRowStyle.current().isCard) {
                DocumentFolderBadgeAndPages(
                    folderName = folderName.takeIf { presentation.showsFolder },
                    tone = documentFolderToneOf(document.folderId, document.folderName),
                    pageCount = document.pageCount,
                    showStar = showFavoriteMarker,
                    dateText = dateText
                )
            } else {
                DocumentFolderAndPages(
                    folderName = folderName,
                    pageCount = document.pageCount,
                    showStar = showFavoriteMarker,
                    dateText = dateText
                )
            }
        }
        DocumentCardStatusRegion(reminder = reminder)
    }
}

/**
 * How many lines a name may take before it ends in an ellipsis: two at the standard text size,
 * three from 130 % and four from 200 %. No line is reserved, so a short name leaves no gap under
 * it. The full name stays in the information sheet and in semantics; the text is never shrunk.
 */
internal fun documentCardTitleMaxLines(fontScale: Float): Int = when {
    fontScale >= 2f -> 4
    fontScale >= 1.3f -> 3
    else -> 2
}

@Composable
private fun DocumentCardTitle(title: String, highlights: List<DocumentSearchRange>) {
    // The display form keeps every character's offset, so the highlights of `listTitle` still apply.
    DocumentCardHighlightedTitle(
        title = documentCardTitleForDisplay(title),
        highlights = highlights,
        maxLines = documentCardTitleMaxLines(LocalDensity.current.fontScale)
    )
}

/**
 * The folder and the page count on one line while they fit. When they do not, the count moves under
 * the folder, which may then take two lines; neither half is shortened to keep the other beside it.
 * A favorite's star follows the page count and moves with it.
 */
@Composable
private fun DocumentFolderAndPages(
    folderName: String,
    pageCount: Int,
    showStar: Boolean,
    dateText: String? = null
) {
    val pageText = documentPagesAndDate(pluralStringResource(R.plurals.page_count, pageCount, pageCount), dateText)
    val style = BeamType.documentCardMeta
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val singleLineText = folderName + DOCUMENT_META_SEPARATOR + pageText
    // The folder icon before the text and, for a favorite, the star after it.
    val iconsWidth = BeamUi.documentChipIcon + BeamUi.space4 +
        if (showStar) BeamUi.space8 + BeamUi.iconMd else Dp(0f)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val staysOnOneLine = remember(singleLineText, style, density, constraints.maxWidth, iconsWidth) {
            documentMetaFitsOneLine(
                measuredWidthPx = textMeasurer.measure(
                    text = AnnotatedString(singleLineText),
                    style = style,
                    maxLines = 1,
                    softWrap = false
                ).size.width + with(density) { iconsWidth.roundToPx() },
                availableWidthPx = constraints.maxWidth
            )
        }
        if (staysOnOneLine) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DocumentFolderLabel(folderName = folderName, maxLines = 1)
                PageCountAndStar(text = DOCUMENT_META_SEPARATOR + pageText, showStar = showStar, maxLines = documentMetaMaxLines(dateText))
            }
            return@BoxWithConstraints
        }
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
            DocumentFolderLabel(folderName = folderName, maxLines = 2)
            PageCountAndStar(text = pageText, showStar = showStar, maxLines = documentMetaMaxLines(dateText))
        }
    }
}

/**
 * The favorite star at the end of the folder line, kept with the page count when the line wraps
 * (2026-10-01, supersedes leading the status region). It is bare: a mark, not a label. The gold fill
 * carries it on the dark card and the gold-brown outline on the light one.
 */
@Composable
internal fun DocumentFavoriteStar(size: Dp = BeamUi.iconMd) {
    val palette = BeamColors.current
    val description = stringResource(R.string.favorites)
    Box(
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = description }
    ) {
        Icon(imageVector = BeamIcons.FavoriteFilled, contentDescription = null, tint = palette.favoriteStarFill)
        Icon(imageVector = BeamIcons.Favorite, contentDescription = null, tint = palette.favoriteStarOutline)
    }
}

/** The page count, then the star when the document is a favorite. */
@Composable
private fun PageCountAndStar(text: String, showStar: Boolean, maxLines: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            style = BeamType.documentCardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
        if (showStar) {
            Spacer(Modifier.width(BeamUi.space8))
            DocumentFavoriteStar()
        }
    }
}

/**
 * Whether two metadata parts share one line. An unmeasured width (0) stacks, so a card that has
 * not been laid out yet never renders a clipped single line.
 */
internal fun documentMetaFitsOneLine(
    measuredWidthPx: Int,
    availableWidthPx: Int
): Boolean = availableWidthPx > 0 && measuredWidthPx <= availableWidthPx

/**
 * The name as the card shows it: the space before each middle-dot segment separator does not
 * break, so a wrapped name ends a line on the separator and never starts one with it. Only the
 * rendering changes; the stored name, search and exports keep the plain space.
 */
internal fun documentCardTitleForDisplay(title: String): String =
    title.replace(TITLE_SEPARATOR, TITLE_SEPARATOR_KEPT_WITH_PREVIOUS)

private const val TITLE_SEPARATOR = " \u00B7 "
private const val TITLE_SEPARATOR_KEPT_WITH_PREVIOUS = "\u00A0\u00B7 "

/** Separates two metadata parts that share one line. */
internal const val DOCUMENT_META_SEPARATOR = " \u00B7 "

/** The page count, then - on a flat search result - its date: `4 str. · dzisiaj`. */
internal fun documentPagesAndDate(pageText: String, dateText: String?): String =
    if (dateText == null) pageText else pageText + DOCUMENT_META_SEPARATOR + dateText

/** An ordinary card keeps its one meta line; a flat search result may wrap its date onto a second. */
internal fun documentMetaMaxLines(dateText: String?): Int = if (dateText == null) 1 else 2

/**
 * The words of a card date in the current configuration, resolved at render time as a heading's
 * are. Today and Yesterday read in lower case inside the meta line.
 */
@Composable
internal fun documentCardDateText(date: DocumentCardDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val today = stringResource(R.string.document_list_today)
    val yesterday = stringResource(R.string.document_list_yesterday)
    return remember(date, locale, today, yesterday) {
        documentCardDateText(date, locale, today = today, yesterday = yesterday)
    }
}

internal fun documentCardDateText(date: DocumentCardDate, locale: Locale, today: String, yesterday: String): String =
    when (date.relativeDay) {
        DocumentListRelativeDay.Today -> today.lowercase(locale)
        DocumentListRelativeDay.Yesterday -> yesterday.lowercase(locale)
        DocumentListRelativeDay.CurrentYear -> DocumentDayFormat.formatWithinYear(date.day, locale)
        DocumentListRelativeDay.FullDate -> DocumentDayFormat.format(date.day, locale)
    }

/**
 * The folder of one document in a row (Quiet Professional): a neutral icon and a name, no container,
 * because the folder is not a filter the user set. A card shows a badge instead
 * ([DocumentFolderBadgeAndPages]). Unfiled is ordinary metadata too, however long the document has been
 * unfiled - the warning colour belongs to reminders and real problems, not to sorting.
 */
@Composable
private fun DocumentFolderLabel(
    folderName: String,
    maxLines: Int
) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.heightIn(min = BeamUi.documentMetadataItemMinHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.Folder,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(BeamUi.documentChipIcon)
        )
        Spacer(Modifier.width(BeamUi.space4))
        Text(
            text = folderName,
            style = BeamType.documentCardMeta,
            color = tint,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}
