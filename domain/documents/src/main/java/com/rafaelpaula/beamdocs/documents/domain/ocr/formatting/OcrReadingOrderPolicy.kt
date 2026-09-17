package com.rafaelpaula.beamdocs.documents.domain.ocr.formatting

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBlock
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPage
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The order one page's blocks are read in, and the only place a block is ever joined to another.
 * Pure: it turns one canonical page into the paragraphs the viewer shows, each a list of lines.
 *
 * This is a presentation rule. The stored layout, its source order, the canonical text and the
 * offsets Smart Organization indexes are untouched; only what the reader sees is arranged here.
 *
 * **It gives up easily, and that is the point.** A page whose size, coordinate space or block boxes
 * are missing, or whose text is rotated, is shown exactly as extracted. So is a page whose blocks
 * overlap, and any section whose two columns are not separated by a clear gutter. Putting an amount
 * on the wrong line is worse than showing the document the way it came out of the engine.
 *
 * **What it does do.** Blocks are read down the page; a block spanning most of the width closes the
 * section above it and stands on its own. Inside a section with two unambiguous columns the left
 * column is read to its end, then the right one. Inside a section without columns, two blocks alone
 * at the same height and not overlapping are a label and its value: they join onto one line with a
 * single space between them. Nothing is added - no colon, no separator, no word.
 *
 * Blocks are ordered; lines never are. A line keeps the position its engine gave it inside its own
 * block, so no line is sorted away from the block it belongs to.
 */
object OcrReadingOrderPolicy {

    /** One page as paragraphs of lines, in reading order. Every source line appears exactly once. */
    fun present(page: CanonicalOcrPage): List<List<String>> {
        val blocks = page.blocks
            .sortedBy { it.readingOrderIndex }
            .map { block -> ReadableBlock(lines = block.readableLines(), block = block) }
            .filter { it.lines.isNotEmpty() }
        val sourceOrder = blocks.map { it.lines }
        if (blocks.size < 2) return sourceOrder

        val pageWidth = page.width?.toFloat()?.takeIf { it > 0f } ?: return sourceOrder
        val pageHeight = page.height?.toFloat()?.takeIf { it > 0f } ?: return sourceOrder
        if (page.coordUnit == CanonicalOcrLayoutContract.COORD_UNIT_UNKNOWN) return sourceOrder

        val positioned = blocks.map { it.positioned(pageWidth, pageHeight) ?: return sourceOrder }
        if (positioned.anyOverlappingPair()) return sourceOrder

        return positioned
            .sortedWith(compareBy({ it.box.top }, { it.box.left }))
            .toSections(pageWidth)
            .flatMap { section -> section.presentSection(pageWidth) }
    }

    /** Runs of blocks separated by a block that spans most of the page width. */
    private fun List<PositionedBlock>.toSections(pageWidth: Float): List<List<PositionedBlock>> {
        val sections = mutableListOf<List<PositionedBlock>>()
        val current = mutableListOf<PositionedBlock>()
        forEach { block ->
            if (block.spansPage(pageWidth)) {
                if (current.isNotEmpty()) {
                    sections += current.toList()
                    current.clear()
                }
                sections += listOf(block)
            } else {
                current += block
            }
        }
        if (current.isNotEmpty()) sections += current.toList()
        return sections
    }

    private fun List<PositionedBlock>.presentSection(pageWidth: Float): List<List<String>> {
        if (size == 1) return listOf(first().lines)
        val columns = asTwoColumns(pageWidth)
        if (columns != null) {
            return (columns.first + columns.second).map { it.lines }
        }
        return byLevel().flatMap { level -> level.presentLevel() }
    }

    /**
     * The section as a left and a right column, or null when it is not unambiguously two of them:
     * a block crossing the middle, an empty side or a gutter too narrow to be a column break all
     * leave the section as one column.
     */
    private fun List<PositionedBlock>.asTwoColumns(
        pageWidth: Float
    ): Pair<List<PositionedBlock>, List<PositionedBlock>>? {
        val middle = pageWidth / 2f
        val left = filter { it.box.right <= middle }
        val right = filter { it.box.left >= middle }
        if (left.size + right.size != size) return null
        if (left.isEmpty() || right.isEmpty()) return null
        val gutter = right.minOf { it.box.left } - left.maxOf { it.box.right }
        if (gutter < pageWidth * MIN_GUTTER_RATIO) return null
        return left to right
    }

    /** Blocks grouped by the height they sit at, each group left to right. */
    private fun List<PositionedBlock>.byLevel(): List<List<PositionedBlock>> {
        val levels = mutableListOf<MutableList<PositionedBlock>>()
        forEach { block ->
            val level = levels.lastOrNull()?.takeIf { it.last().isAtSameLevelAs(block) }
            if (level == null) {
                levels += mutableListOf(block)
            } else {
                level += block
            }
        }
        return levels.map { level -> level.sortedBy { it.box.left } }
    }

    /**
     * One height: a label and its value when exactly two blocks of one line each share it without
     * overlapping, otherwise every block of it on its own, left to right.
     */
    private fun List<PositionedBlock>.presentLevel(): List<List<String>> {
        if (size != 2) return map { it.lines }
        val label = first()
        val value = last()
        val isLabelAndValue = label.lines.size == 1 &&
            value.lines.size == 1 &&
            label.box.right <= value.box.left
        return if (isLabelAndValue) {
            listOf(listOf("${label.lines.single()} ${value.lines.single()}"))
        } else {
            map { it.lines }
        }
    }

    private fun CanonicalOcrBlock.readableLines(): List<String> =
        lines
            .sortedBy { it.readingOrderIndex }
            .map { it.text.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { text.lines().map { it.trim() }.filter { it.isNotBlank() } }

    private fun List<PositionedBlock>.anyOverlappingPair(): Boolean =
        indices.any { first ->
            ((first + 1) until size).any { second -> this[first].overlaps(this[second]) }
        }

    private data class ReadableBlock(
        val lines: List<String>,
        val block: CanonicalOcrBlock
    ) {
        /** The same block with a box worth trusting, or null when there is nothing to trust. */
        fun positioned(pageWidth: Float, pageHeight: Float): PositionedBlock? {
            val box = block.bbox ?: return null
            if (box.right <= box.left || box.bottom <= box.top) return null
            if (box.left < -OUT_OF_PAGE_TOLERANCE || box.top < -OUT_OF_PAGE_TOLERANCE) return null
            if (box.right > pageWidth + OUT_OF_PAGE_TOLERANCE) return null
            if (box.bottom > pageHeight + OUT_OF_PAGE_TOLERANCE) return null
            if (abs(block.angleDeg ?: 0f) > MAX_ANGLE_DEG) return null
            return PositionedBlock(lines = lines, box = box)
        }
    }

    private data class PositionedBlock(
        val lines: List<String>,
        val box: CanonicalOcrBox
    ) {
        fun spansPage(pageWidth: Float): Boolean =
            box.right - box.left >= pageWidth * FULL_WIDTH_RATIO

        fun isAtSameLevelAs(other: PositionedBlock): Boolean {
            val tolerance =
                min(box.bottom - box.top, other.box.bottom - other.box.top) * LEVEL_TOLERANCE
            val centre = (box.top + box.bottom) / 2f
            val otherCentre = (other.box.top + other.box.bottom) / 2f
            return abs(centre - otherCentre) <= tolerance
        }

        fun overlaps(other: PositionedBlock): Boolean =
            max(box.left, other.box.left) < min(box.right, other.box.right) &&
                max(box.top, other.box.top) < min(box.bottom, other.box.bottom)
    }

    /** A block wider than this share of the page closes the section above it. */
    private const val FULL_WIDTH_RATIO = 0.6f

    /** A gap narrower than this share of the page is not a column break. */
    private const val MIN_GUTTER_RATIO = 0.04f

    /** Share of the shorter block's height two vertical centres may differ by and still be level. */
    private const val LEVEL_TOLERANCE = 0.4f

    /** Text tilted by more than this is not laid out in rows and columns any more. */
    private const val MAX_ANGLE_DEG = 5f

    /** Rounding leaves boxes a hair outside the page; more than this means the wrong space. */
    private const val OUT_OF_PAGE_TOLERANCE = 2f
}
