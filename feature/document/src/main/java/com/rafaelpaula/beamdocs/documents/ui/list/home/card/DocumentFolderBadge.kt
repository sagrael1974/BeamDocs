package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentCard
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** Marks the folder badge of a card-style document, for the tests that find, measure or miss it. */
internal const val DOCUMENT_FOLDER_BADGE_TAG = "document_folder_badge"

/**
 * The meta line of a card-style document (S3-B3a1): the folder as a badge in its tone, then the page
 * count after a gap, with no separator dot. Badge and count share a line while their measured widths
 * fit; otherwise the count moves under the badge, which keeps one line and ends in an ellipsis. On a
 * list scoped to one folder [folderName] is null and the page count stands alone. The favorite star,
 * when a surface still draws it here, follows the count.
 */
@Composable
internal fun DocumentFolderBadgeAndPages(
    folderName: String?,
    tone: BeamFolderTone,
    pageCount: Int,
    showStar: Boolean,
    dateText: String? = null
) {
    val pageText = documentPagesAndDate(pluralStringResource(R.plurals.page_count, pageCount, pageCount), dateText)
    if (folderName == null) {
        DocumentPageCount(text = pageText, showStar = showStar, maxLines = documentMetaMaxLines(dateText))
        return
    }
    val badgeStyle = BeamType.documentFolderBadge
    val pageStyle = BeamType.documentCardMeta
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    // The badge's own padding, the gap to the count and, for a favorite, the star after it.
    val chromeWidth = BeamDocumentCard.badgePaddingHorizontal * 2 + BeamDocumentCard.badgeGap +
        if (showStar) BeamUi.space8 + BeamUi.iconMd else Dp(0f)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val staysOnOneLine = remember(folderName, pageText, badgeStyle, pageStyle, density, constraints.maxWidth, chromeWidth) {
            val badgeText = textMeasurer.measure(AnnotatedString(folderName), badgeStyle, maxLines = 1, softWrap = false)
            val countText = textMeasurer.measure(AnnotatedString(pageText), pageStyle, maxLines = 1, softWrap = false)
            documentMetaFitsOneLine(
                measuredWidthPx = badgeText.size.width + countText.size.width + with(density) { chromeWidth.roundToPx() },
                availableWidthPx = constraints.maxWidth
            )
        }
        if (staysOnOneLine) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DocumentFolderBadge(folderName = folderName, tone = tone)
                Spacer(Modifier.width(BeamDocumentCard.badgeGap))
                DocumentPageCount(text = pageText, showStar = showStar, maxLines = documentMetaMaxLines(dateText))
            }
            return@BoxWithConstraints
        }
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
            DocumentFolderBadge(folderName = folderName, tone = tone)
            DocumentPageCount(text = pageText, showStar = showStar, maxLines = documentMetaMaxLines(dateText))
        }
    }
}

/**
 * The folder of one document as a badge: the name in the tone's content colour on its container,
 * one line with an ellipsis. No icon: the tone and the name carry the folder, and the name is text,
 * so colour is never the only cue. Unfiled documents take the neutral tone and the unfiled name.
 */
@Composable
private fun DocumentFolderBadge(folderName: String, tone: BeamFolderTone) {
    val shape = RoundedCornerShape(BeamDocumentCard.badgeRadius)
    Box(
        modifier = Modifier
            .testTag(DOCUMENT_FOLDER_BADGE_TAG)
            .clip(shape)
            .background(tone.container)
            .padding(
                horizontal = BeamDocumentCard.badgePaddingHorizontal,
                vertical = BeamDocumentCard.badgePaddingVertical
            )
    ) {
        Text(
            text = folderName,
            style = BeamType.documentFolderBadge,
            color = tone.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The page count in the meta role, then the star when the surface draws a favorite here. */
@Composable
private fun DocumentPageCount(text: String, showStar: Boolean, maxLines: Int) {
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
