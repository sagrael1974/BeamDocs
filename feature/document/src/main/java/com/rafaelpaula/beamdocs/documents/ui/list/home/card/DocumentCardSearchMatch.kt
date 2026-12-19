package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentCard
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchRange
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSearchTextLine

/** Test tags of a card's Search match (szukaj-b P5). */
internal object DocumentCardMatchTestTags {
    const val TitleHighlight = "document_card_title_highlight"
    const val TextLine = "document_card_text_match_line"
}

/**
 * The line as the card draws it, after the words that did not fit were dropped. A test key only:
 * accessibility reads the line's spoken sentence, never this value.
 */
internal val DrawnTextMatchLine = SemanticsPropertyKey<DocumentSearchTextLine>("DrawnTextMatchLine")
private var SemanticsPropertyReceiver.drawnTextMatchLine by DrawnTextMatchLine

/**
 * A card's name with its Search [highlights] (szukaj-b P5, owner `BeamDocs_App_Flow.md` "2026-12-19
 * Search match"): matched characters in `on-primary-container` on a `primary-container` fill with
 * radius 4. A match beyond the name's ellipsis is not drawn. Without highlights it is today's name.
 */
@Composable
internal fun DocumentCardHighlightedTitle(title: String, highlights: List<DocumentSearchRange>, maxLines: Int) {
    val colors = MaterialTheme.colorScheme
    val text = remember(title, highlights, colors.onPrimaryContainer) {
        highlightedText(title, highlights, SpanStyle(color = colors.onPrimaryContainer))
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (highlights.isEmpty()) Modifier else Modifier.testTag(DocumentCardMatchTestTags.TitleHighlight))
            .matchHighlights(layout, highlights, colors.primaryContainer),
        style = BeamType.documentCardTitle,
        color = colors.onSurface,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it }
    )
}

/**
 * The recognised-text line of a Search result: the text icon and ONE line, the match highlighted
 * and bold. Words before the match are dropped first until the match starts inside the line; the
 * end is the text's own ellipsis. Spoken once as `search_text_match_spoken`.
 */
@Composable
internal fun DocumentCardTextMatchLine(line: DocumentSearchTextLine, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val style = BeamType.documentCardMeta
    val spoken = stringResource(R.string.search_text_match_spoken, spokenLineText(line))
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DocumentCardMatchTestTags.TextLine),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.Ocr,
            contentDescription = null,
            modifier = Modifier.size(BeamDocumentCard.textMatchIcon),
            tint = colors.onSurfaceVariant
        )
        Spacer(Modifier.width(BeamDocumentCard.textMatchIconGap))
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val maxWidth = constraints.maxWidth
            val fitted = remember(line, style, density, maxWidth) {
                fittedTextLine(line) { candidate -> matchStartFits(measurer, candidate, style, maxWidth) }
            }
            val text = remember(fitted, colors.onPrimaryContainer) {
                highlightedText(
                    fitted.text,
                    fitted.highlights,
                    SpanStyle(color = colors.onPrimaryContainer, fontWeight = MatchWeight)
                )
            }
            var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
            Text(
                text = text,
                modifier = Modifier
                    .clearAndSetSemantics {
                        contentDescription = spoken
                        drawnTextMatchLine = fitted
                        getTextLayoutResult { results -> layout?.let(results::add) != null }
                    }
                    .matchHighlights(layout, fitted.highlights, colors.primaryContainer),
                style = style,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layout = it }
            )
        }
    }
}

private val MatchWeight = FontWeight.Bold

/** [line] without as few words before its match as needed for [fits]; at worst "…" and the match. */
internal fun fittedTextLine(
    line: DocumentSearchTextLine,
    fits: (DocumentSearchTextLine) -> Boolean
): DocumentSearchTextLine {
    val words = line.wordsBeforeMatch
    for (dropped in 0 until words) {
        val candidate = line.droppingWordsBeforeMatch(dropped)
        if (fits(candidate)) return candidate
    }
    return line.droppingWordsBeforeMatch(words)
}

/** The spoken words of [line]: its text without the cut marks at either end. */
internal fun spokenLineText(line: DocumentSearchTextLine): String =
    line.text.removePrefix(DocumentSearchTextLine.Ellipsis).removeSuffix(DocumentSearchTextLine.Ellipsis).trim()

/**
 * Whether [line] drawn on one line of [maxWidth] px shows its first match whole before the end's
 * ellipsis, or the whole line fits.
 */
private fun matchStartFits(measurer: TextMeasurer, line: DocumentSearchTextLine, style: TextStyle, maxWidth: Int): Boolean {
    // Measured as drawn: the match is bold and so wider than the plain text.
    val layout = measurer.measure(
        text = highlightedText(line.text, line.highlights, SpanStyle(fontWeight = MatchWeight)),
        style = style,
        maxLines = 1,
        softWrap = false,
        constraints = Constraints(maxWidth = Constraints.Infinity)
    )
    if (layout.size.width <= maxWidth) return true
    val matchEnd = line.highlights.firstOrNull { it.start == line.matchStart }?.end ?: (line.matchStart + 1)
    val lastIndex = (matchEnd - 1).coerceIn(0, line.text.length - 1)
    val ellipsis = measurer.measure(AnnotatedString(DocumentSearchTextLine.Ellipsis), style = style).size.width
    val first = layout.getBoundingBox(line.matchStart.coerceIn(0, line.text.length - 1))
    val last = layout.getBoundingBox(lastIndex)
    return first.left >= 0f && maxOf(first.right, last.right) <= maxWidth - ellipsis
}

private fun highlightedText(text: String, highlights: List<DocumentSearchRange>, style: SpanStyle): AnnotatedString =
    AnnotatedString.Builder(text).apply {
        highlights.forEach { range ->
            val end = minOf(range.end, text.length)
            if (range.start < end) addStyle(style, range.start, end)
        }
    }.toAnnotatedString()

/** The rounded fill behind every drawn character of [ranges], one box per text line, clipped at the ellipsis. */
private fun Modifier.matchHighlights(
    layout: TextLayoutResult?,
    ranges: List<DocumentSearchRange>,
    fill: Color,
    radius: Dp = BeamDocumentCard.matchHighlightRadius,
    inset: Dp = BeamDocumentCard.matchHighlightInset
): Modifier = if (ranges.isEmpty()) {
    this
} else {
    drawBehind {
        val result = layout ?: return@drawBehind
        val lastLine = result.lineCount - 1
        val visibleEnd = if (result.isLineEllipsized(lastLine)) {
            result.getLineEnd(lastLine, visibleEnd = true)
        } else {
            result.layoutInput.text.length
        }
        val corner = CornerRadius(radius.toPx(), radius.toPx())
        val pad = inset.toPx()
        ranges.forEach { range ->
            val end = minOf(range.end, visibleEnd, result.layoutInput.text.length)
            (range.start until end).groupBy(result::getLineForOffset).forEach { (line, offsets) ->
                val boxes = offsets.map(result::getBoundingBox)
                val left = (boxes.minOf { it.left } - pad).coerceAtLeast(0f)
                val right = (boxes.maxOf { it.right } + pad).coerceAtMost(size.width)
                if (right > left) {
                    val top = result.getLineTop(line)
                    drawRoundRect(fill, Offset(left, top), Size(right - left, result.getLineBottom(line) - top), corner)
                }
            }
        }
    }
}
