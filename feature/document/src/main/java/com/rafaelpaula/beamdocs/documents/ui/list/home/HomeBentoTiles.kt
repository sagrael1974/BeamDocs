package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.components.documentListHeaderLabel
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_META_SEPARATOR
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.deadlineWords
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary

/** A bento row's minimum height; the last-scan tile spans two rows and the gap between them. */
internal val HomeBentoTileMinHeight = BeamUi.space48 * 2 + BeamUi.space16
private val UnfiledTileMinHeight = BeamUi.space48 + BeamUi.space20
private val LastScanPaperWidth = BeamUi.space48 + BeamUi.space20
private val LastScanPaperHeight = BeamUi.space48 + BeamUi.space32

/** Newest scan: its name, folder, pages and day on the tonal tile, over a drawn sheet, not a PDF render. */
@Composable
internal fun LastScanTile(
    scan: HomeLatestScan,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val document = scan.document
    val pages = pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)
    val meta = pages + DOCUMENT_META_SEPARATOR + documentListHeaderLabel(scan.day).primary
    BentoSurface(
        onClick = onClick,
        color = palette.lastScanTileContainer,
        contentColor = palette.lastScanTileContent,
        border = null,
        modifier = modifier.testTag(DocumentListTestTags.HomeTileLastScan)
    ) {
        Column(modifier = Modifier.fillMaxHeight().padding(BeamUi.space16)) {
            TileLabel(stringResource(R.string.home_tile_last_scan))
            // In the flow, never under the title: light text over the light paper would not read.
            DecorativePaper(modifier = Modifier.align(Alignment.End))
            Spacer(Modifier.weight(1f).heightIn(min = BeamUi.space8))
            Text(
                text = document.listTitle,
                modifier = Modifier.fillMaxWidth(),
                style = LastScanTitleStyle(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.padding(top = BeamUi.space8),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FolderChip(document.folderName ?: stringResource(R.string.unfiled_documents), palette)
            }
            Text(
                text = meta,
                modifier = Modifier.padding(top = BeamUi.space4),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

/** Open due dates: the count and the most urgent date in the document card's words ([deadlineWords]). */
@Composable
internal fun DueDatesTile(
    summary: ReminderSummary,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val colors = dueTileColors(palette)
    val label = stringResource(R.string.home_tile_due_dates)
    val words = deadlineWords(summary.mostUrgent)
    val spokenCount = pluralStringResource(R.plurals.cd_home_reminders_bar_count, summary.count, summary.count)
    BentoSurface(
        onClick = onClick,
        color = colors.first,
        contentColor = colors.second,
        border = if (palette.isDark) BorderStroke(BeamUi.borderThin, palette.borderSoft) else null,
        modifier = modifier
            .testTag(DocumentListTestTags.HomeTileDueDates)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, $spokenCount, ${words.description}"
            }
    ) {
        TileIcon(BeamIcons.Reminder, colors.second, Modifier.align(Alignment.TopEnd))
        Column(modifier = Modifier.fillMaxHeight().padding(BeamUi.space16).semantics { hideFromAccessibility() }) {
            TileLabel(label)
            Spacer(Modifier.weight(1f).heightIn(min = BeamUi.space8))
            if (words.label == null) {
                Text(
                    text = countWithWords(summary.count.toString(), " " + words.value, bigNumber = true),
                    style = countLineStyle()
                )
            } else {
                // Overdue gets its own line in the overdue colour, so the count never reads as
                // "N overdue" when only the most urgent one is.
                Text(text = countWithWords(summary.count.toString(), "", bigNumber = true), style = countLineStyle())
                Text(
                    text = words.oneLine,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (palette.isDark) palette.overdueContent else colors.second
                )
            }
        }
    }
}

/** The library total; a fact, not an entry, so it has no button role. */
@Composable
internal fun OnThisPhoneTile(count: Int, modifier: Modifier = Modifier) {
    val palette = BeamColors.current
    val label = stringResource(R.string.home_tile_on_this_phone)
    val documents = pluralStringResource(R.plurals.home_tile_documents, count, count)
    BentoSurface(
        onClick = null,
        color = palette.surface,
        contentColor = palette.text,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft),
        modifier = modifier
            .testTag(DocumentListTestTags.HomeTileOnThisPhone)
            .semantics(mergeDescendants = true) { contentDescription = "$label, $documents" }
    ) {
        TileIcon(BeamIcons.PagesStack, palette.iconSecondary, Modifier.align(Alignment.TopEnd))
        Column(modifier = Modifier.fillMaxHeight().padding(BeamUi.space16).semantics { hideFromAccessibility() }) {
            TileLabel(label)
            Spacer(Modifier.weight(1f).heightIn(min = BeamUi.space8))
            Text(text = numberAsBig(documents, count), style = countLineStyle())
        }
    }
}

/** Documents in no folder, over the whole library; opens the unassigned list. */
@Composable
internal fun UnfiledTile(count: Int, onClick: (() -> Unit)?) {
    val palette = BeamColors.current
    val text = pluralStringResource(R.plurals.home_tile_unfiled, count, count)
    val countWithNoun = pluralStringResource(R.plurals.home_tile_documents, count, count)
    BentoSurface(
        onClick = onClick,
        color = palette.surface,
        contentColor = palette.text,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UnfiledTileMinHeight)
            .testTag(DocumentListTestTags.HomeTileUnfiled)
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = BeamUi.space16, end = BeamUi.space10, top = BeamUi.space10, bottom = BeamUi.space10),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Folder,
                contentDescription = null,
                tint = palette.iconSecondary,
                modifier = Modifier.size(BeamUi.iconLg)
            )
            Text(
                text = countAndNounAsBold(text, countWithNoun, count),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal)
            )
            Box(
                modifier = Modifier
                    .size(BeamUi.space48 - BeamUi.space4)
                    .background(palette.folderChipContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = BeamIcons.Forward,
                    contentDescription = null,
                    tint = palette.folderChipContent,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    }
}

/**
 * Light: the sunflower container with its ink. Dark (Granat przygaszony): a plain card with an amber
 * number, `docs/design.md` -> Redesign B; the outline is its separation cue on the dark ladder.
 */
internal fun dueTileColors(palette: BeamPalette): Pair<Color, Color> =
    if (palette.isDark) {
        palette.surface to palette.badgeDeadlineContent
    } else {
        palette.warningCont to palette.onWarningCont
    }

@Composable
private fun BentoSurface(
    onClick: (() -> Unit)?,
    color: Color,
    contentColor: Color,
    border: BorderStroke?,
    modifier: Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.extraLarge,
    content: @Composable BoxScope.() -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color,
            contentColor = contentColor,
            border = border
        ) { Box(content = content) }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            contentColor = contentColor,
            border = border
        ) { Box(content = content) }
    }
}

@Composable
private fun ColumnScope.TileLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(end = BeamUi.space32),
        style = MaterialTheme.typography.labelMedium
    )
}

@Composable
private fun TileIcon(imageVector: ImageVector, tint: Color, modifier: Modifier) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = tint,
        modifier = modifier
            .padding(BeamUi.space16)
            .size(BeamUi.iconLg)
    )
}

@Composable
private fun FolderChip(name: String, palette: BeamPalette) {
    Text(
        text = name,
        modifier = Modifier
            .background(palette.folderChipContainer, MaterialTheme.shapes.small)
            .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4 / 2),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = palette.folderChipContent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** A sheet of paper drawn with lines; decoration only, hidden from accessibility. */
@Composable
private fun DecorativePaper(modifier: Modifier) {
    val paper = BeamColors.onPaper
    Column(
        modifier = modifier
            .padding(end = BeamUi.space4)
            .rotate(6f)
            .width(LastScanPaperWidth)
            .heightIn(min = LastScanPaperHeight)
            .background(paper.surface, MaterialTheme.shapes.small)
            .padding(horizontal = BeamUi.space8, vertical = BeamUi.space10)
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        PaperLine(fraction = 0.6f, color = paper.text, thick = true)
        listOf(1f, 0.88f, 0.94f, 0.7f).forEach { PaperLine(fraction = it, color = paper.borderSoft, thick = false) }
    }
}

@Composable
private fun PaperLine(fraction: Float, color: Color, thick: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth(fraction)
            .heightIn(min = if (thick) BeamUi.space4 else BeamUi.space4 / 2, max = if (thick) BeamUi.space4 else BeamUi.space4 / 2)
            .background(color, CircleShape)
    )
}

/** One line whose big number and small words share a baseline; the paragraph height fits the number. */
@Composable
private fun countLineStyle(): TextStyle =
    MaterialTheme.typography.labelMedium.copy(lineHeight = BeamType.screenTitle.lineHeight)

@Composable
private fun countWithWords(number: String, words: String, bigNumber: Boolean): AnnotatedString {
    val big = BeamType.screenTitle
    return buildAnnotatedString {
        if (bigNumber) {
            withStyle(SpanStyle(fontFamily = big.fontFamily, fontWeight = big.fontWeight, fontSize = big.fontSize)) {
                append(number)
            }
        } else {
            append(number)
        }
        append(words)
    }
}

/** [text] with the first occurrence of [count] drawn in the big title style. */
@Composable
private fun numberAsBig(text: String, count: Int): AnnotatedString {
    val big = BeamType.screenTitle
    return styleNumber(text, count, SpanStyle(fontFamily = big.fontFamily, fontWeight = big.fontWeight, fontSize = big.fontSize))
}

/**
 * [text] with the count and its noun in bold ("**7 dokumentów** bez folderu"): [countWithNoun] is the
 * same count's `home_tile_documents` form. A locale whose sentence does not contain that form bolds
 * the number alone. One string, so a screen reader reads one sentence.
 */
private fun countAndNounAsBold(text: String, countWithNoun: String, count: Int): AnnotatedString {
    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    val start = text.indexOf(countWithNoun)
    if (start < 0) return styleNumber(text, count, bold)
    return buildAnnotatedString {
        append(text)
        addStyle(bold, start, start + countWithNoun.length)
    }
}

/** The board's last-scan title, 21/23 sp in the `headline-small` family. */
@Composable
private fun LastScanTitleStyle(): TextStyle =
    MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp, lineHeight = 23.sp)

private fun styleNumber(text: String, count: Int, style: SpanStyle): AnnotatedString {
    val number = count.toString()
    val start = text.indexOf(number)
    if (start < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        addStyle(style, start, start + number.length)
    }
}
