package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/**
 * The text column beside a card's thumbnail: the name, the folder and the page count, then the
 * statuses. Everything but the thumbnail starts at this column's edge, so nothing else ever sits
 * under the thumbnail. The favorite star leads the statuses, so it takes no width from the name and
 * covers nothing on the page.
 */
@Composable
internal fun DocumentCardHeadline(
    document: DocumentUiModel,
    reminder: DocumentReminderUiModel?,
    showFavoriteMarker: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            DocumentCardTitle(title = document.listTitle)
            DocumentFolderAndPages(
                folderName = document.folderName ?: stringResource(R.string.unfiled_documents),
                pageCount = document.pageCount
            )
        }
        DocumentCardStatusRegion(
            reminder = reminder,
            isSignedCopy = document.isSignedCopy,
            isFavorite = showFavoriteMarker
        )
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
private fun DocumentCardTitle(title: String) {
    Text(
        text = documentCardTitleForDisplay(title),
        modifier = Modifier.fillMaxWidth(),
        style = BeamType.documentCardTitle,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = documentCardTitleMaxLines(LocalDensity.current.fontScale),
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * The folder and the page count on one line while they fit. When they do not, the count moves under
 * the folder, which may then take two lines; neither half is shortened to keep the other beside it.
 */
@Composable
private fun DocumentFolderAndPages(
    folderName: String,
    pageCount: Int
) {
    val pageText = pluralStringResource(R.plurals.page_count, pageCount, pageCount)
    val style = BeamType.documentCardMeta
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val singleLineText = folderName + DOCUMENT_META_SEPARATOR + pageText
    val leadingWidth = BeamUi.documentChipIcon + BeamUi.space4
    val metaColor = MaterialTheme.colorScheme.onSurfaceVariant
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val staysOnOneLine = remember(singleLineText, style, density, constraints.maxWidth, leadingWidth) {
            documentMetaFitsOneLine(
                measuredWidthPx = textMeasurer.measure(
                    text = AnnotatedString(singleLineText),
                    style = style,
                    maxLines = 1,
                    softWrap = false
                ).size.width + with(density) { leadingWidth.roundToPx() },
                availableWidthPx = constraints.maxWidth
            )
        }
        if (staysOnOneLine) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DocumentFolderLabel(folderName = folderName, maxLines = 1)
                Text(text = DOCUMENT_META_SEPARATOR + pageText, style = style, color = metaColor, maxLines = 1)
            }
            return@BoxWithConstraints
        }
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
            DocumentFolderLabel(folderName = folderName, maxLines = 2)
            Text(
                text = pageText,
                style = style,
                color = metaColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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

/**
 * The folder of one document: a neutral icon and a name, no container, because the folder is not
 * a filter the user set. Unfiled is ordinary metadata too, however long the document has been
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
