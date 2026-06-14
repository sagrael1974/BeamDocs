package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBlock
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegment
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

class OcrStructuralSegmenter @Inject constructor() {

    fun analyze(layout: CanonicalOcrLayout): OcrStructuralSegmentationResult {
        val blocks = layout.indexedBlocks()
        val segments = mutableListOf<IndexedOcrStructuralSegment>()
        val claimed = mutableSetOf<String>()

        blocks.forEach { block ->
            when {
                block.isPaymentLike() -> segments += block.toSegment(OcrTextStructuralSegmentType.PAYMENT, 88, "PAYMENT_CUE")
                block.isTableLike() -> segments += block.toSegment(OcrTextStructuralSegmentType.TABLE_LIKE, 78, "TABLE_SHAPE")
            }
        }
        claimed += segments.flatMap { it.blockKeys }

        layout.pages.forEach { page ->
            val pageBlocks = blocks.filter { it.pageIndex == page.pageIndex }
            val header = pageBlocks
                .filterNot { it.key in claimed }
                .take(HEADER_BLOCK_LIMIT)
                .takeIf { it.size >= MIN_HEADER_BLOCKS && pageBlocks.size >= MIN_BLOCKS_FOR_HEADER }
            if (header != null) {
                segments += header.toSegment(OcrTextStructuralSegmentType.HEADER, 62, "PAGE_START")
                claimed += header.map { it.key }
            }

            val footer = pageBlocks
                .filterNot { it.key in claimed }
                .takeLast(FOOTER_BLOCK_LIMIT)
                .takeIf { it.size == FOOTER_BLOCK_LIMIT && pageBlocks.size >= MIN_BLOCKS_FOR_FOOTER && it.first().isFooterLike() }
            if (footer != null) {
                segments += footer.toSegment(OcrTextStructuralSegmentType.FOOTER, 70, "FOOTER_CUE")
                claimed += footer.map { it.key }
            }
        }

        blocks
            .filterNot { it.key in claimed }
            .groupConsecutive()
            .forEach { group ->
                if (group.isAddressLike()) {
                    segments += group.toSegment(OcrTextStructuralSegmentType.ADDRESS, 74, "ADDRESS_SHAPE")
                    claimed += group.map { it.key }
                }
            }

        blocks
            .filterNot { it.key in claimed }
            .groupConsecutive()
            .filter { it.isNotEmpty() }
            .forEach { group ->
                segments += group.toSegment(OcrTextStructuralSegmentType.BODY, 56, "UNCLAIMED_TEXT")
            }

        return OcrStructuralSegmentationResult(
            segments = segments
                .sortedWith(compareBy({ it.pageIndex }, { it.startBlockIndex }, { it.startOffset }))
                .map { it.toDomainSegment() }
        )
    }

    fun segment(layout: CanonicalOcrLayout): String = encode(analyze(layout).segments)

    private fun encode(segments: List<OcrTextStructuralSegment>): String =
        Json.encodeToString(
            JsonObject.serializer(),
            JsonObject(
                linkedMapOf(
                    "version" to JsonPrimitive(SEGMENTER_VERSION),
                    "containsRawValues" to JsonPrimitive(false),
                    "segments" to JsonArray(segments.map { it.toJsonObject() })
                )
            )
        )

    private fun OcrTextStructuralSegment.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "type" to JsonPrimitive(type.name),
                "pageIndex" to JsonPrimitive(pageIndex),
                "startBlockIndex" to JsonPrimitive(startBlockIndex),
                "endBlockIndex" to JsonPrimitive(endBlockIndex),
                "startOffset" to JsonPrimitive(startOffset),
                "endOffset" to JsonPrimitive(endOffset),
                "confidence" to JsonPrimitive(confidence),
                "reason" to JsonPrimitive(reason)
            )
        )

    private fun CanonicalOcrLayout.indexedBlocks(): List<IndexedOcrBlock> {
        val indexed = mutableListOf<IndexedOcrBlock>()
        var offset = 0
        pages.forEachIndexed { pagePosition, page ->
            if (pagePosition > 0) offset += PAGE_SEPARATOR.length
            page.blocks.forEachIndexed { blockPosition, block ->
                if (blockPosition > 0) offset += BLOCK_SEPARATOR.length
                val text = block.normalizedText()
                val start = offset
                val end = start + text.length
                indexed += IndexedOcrBlock(
                    key = "${page.pageIndex}:${block.readingOrderIndex}:${block.id}",
                    pageIndex = page.pageIndex,
                    pageBlockIndex = block.readingOrderIndex,
                    startOffset = start,
                    endOffset = end,
                    text = text,
                    lineTexts = block.lines.map { it.text.trim() }.filter { it.isNotBlank() }
                )
                offset = end
            }
        }
        return indexed
    }

    private fun CanonicalOcrBlock.normalizedText(): String =
        lines.joinToString(separator = "\n") { it.text }.trim().ifBlank { text.trim() }

    private fun IndexedOcrBlock.isPaymentLike(): Boolean {
        val lower = text.lowercase()
        val hasPaymentCue = PAYMENT_CUES.any { lower.contains(it) }
        val hasIban = IBAN_REGEX.containsMatchIn(text)
        val hasCurrency = CURRENCY_REGEX.containsMatchIn(text)
        return hasIban || (hasPaymentCue && hasCurrency)
    }

    private fun IndexedOcrBlock.isTableLike(): Boolean {
        if (lineTexts.size < MIN_TABLE_LINES) return false
        val denseLines = lineTexts.count { line ->
            NUMBER_TOKEN_REGEX.findAll(line).count() >= MIN_TABLE_NUMBER_TOKENS ||
                CURRENCY_REGEX.containsMatchIn(line)
        }
        return denseLines >= MIN_TABLE_DENSE_LINES
    }

    private fun IndexedOcrBlock.isFooterLike(): Boolean {
        val lower = text.lowercase()
        return FOOTER_CUES.any { lower.contains(it) } ||
            lineTexts.any { PAGE_NUMBER_REGEX.containsMatchIn(it) }
    }

    private fun List<IndexedOcrBlock>.isAddressLike(): Boolean {
        if (size !in MIN_ADDRESS_BLOCKS..MAX_ADDRESS_BLOCKS) return false
        val combined = joinToString(separator = "\n") { it.text }
        val lower = combined.lowercase()
        val hasAddressCue = ADDRESS_CUES.any { lower.contains(it) }
        val hasPostalShape = POSTAL_CODE_REGEX.containsMatchIn(combined)
        val compactLines = flatMap { it.lineTexts }.count { it.length in 4..56 }
        return compactLines >= MIN_ADDRESS_LINES && (hasAddressCue || hasPostalShape)
    }

    private fun List<IndexedOcrBlock>.groupConsecutive(): List<List<IndexedOcrBlock>> {
        if (isEmpty()) return emptyList()
        val groups = mutableListOf<MutableList<IndexedOcrBlock>>()
        forEach { block ->
            val previous = groups.lastOrNull()?.lastOrNull()
            if (previous != null &&
                previous.pageIndex == block.pageIndex &&
                previous.pageBlockIndex + 1 == block.pageBlockIndex
            ) {
                groups.last() += block
            } else {
                groups += mutableListOf(block)
            }
        }
        return groups
    }

    private fun IndexedOcrBlock.toSegment(
        type: OcrTextStructuralSegmentType,
        confidence: Int,
        reason: String
    ): IndexedOcrStructuralSegment = listOf(this).toSegment(type, confidence, reason)

    private fun List<IndexedOcrBlock>.toSegment(
        type: OcrTextStructuralSegmentType,
        confidence: Int,
        reason: String
    ): IndexedOcrStructuralSegment {
        val ordered = sortedBy { it.pageBlockIndex }
        return IndexedOcrStructuralSegment(
            type = type,
            pageIndex = ordered.first().pageIndex,
            startBlockIndex = ordered.first().pageBlockIndex,
            endBlockIndex = ordered.last().pageBlockIndex,
            startOffset = ordered.first().startOffset,
            endOffset = ordered.last().endOffset,
            confidence = confidence,
            reason = reason,
            blockKeys = ordered.map { it.key }
        )
    }

    private fun IndexedOcrStructuralSegment.toDomainSegment(): OcrTextStructuralSegment =
        OcrTextStructuralSegment(
            type = type,
            pageIndex = pageIndex,
            startBlockIndex = startBlockIndex,
            endBlockIndex = endBlockIndex,
            startOffset = startOffset,
            endOffset = endOffset,
            confidence = confidence,
            reason = reason
        )

    companion object {
        const val SEGMENTER_VERSION = 1

        private const val HEADER_BLOCK_LIMIT = 1
        private const val FOOTER_BLOCK_LIMIT = 1
        private const val MIN_HEADER_BLOCKS = 1
        private const val MIN_BLOCKS_FOR_HEADER = 4
        private const val MIN_BLOCKS_FOR_FOOTER = 5
        private const val MIN_TABLE_LINES = 3
        private const val MIN_TABLE_DENSE_LINES = 2
        private const val MIN_TABLE_NUMBER_TOKENS = 2
        private const val MIN_ADDRESS_BLOCKS = 1
        private const val MAX_ADDRESS_BLOCKS = 3
        private const val MIN_ADDRESS_LINES = 2
        private const val PAGE_SEPARATOR = "\n\n"
        private const val BLOCK_SEPARATOR = "\n\n"

        private val PAYMENT_CUES = listOf(
            "iban", "account", "konto", "rachunek", "payment", "payable",
            "przelew", "zaplaty", "zahlung", "bank transfer"
        )
        private val ADDRESS_CUES = listOf(
            "street", "strasse", "str.", "ul.", "al.", "avenue", "road", "platz"
        )
        private val FOOTER_CUES = listOf(
            "www.", "email", "e-mail", "kontakt", "contact", "telefon", "phone"
        )
        private val CURRENCY_REGEX = Regex("""(?i)(\b\d+[.,]\d{2}\b|\b(pln|eur|usd|gbp|zloty|euro)\b)""")
        private val IBAN_REGEX = Regex("""(?i)\b[A-Z]{2}\d{2}[A-Z0-9 ]{8,}\b""")
        private val NUMBER_TOKEN_REGEX = Regex("""\b\d{2,}\b""")
        private val POSTAL_CODE_REGEX = Regex("""\b(\d{2}-\d{3}|\d{5}|\d{4,5})\b""")
        private val PAGE_NUMBER_REGEX = Regex("""(?i)\b(page|seite|strona)\s+\d+\b""")
    }
}

data class OcrStructuralSegmentationResult(
    val segments: List<OcrTextStructuralSegment>
)

private data class IndexedOcrBlock(
    val key: String,
    val pageIndex: Int,
    val pageBlockIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val text: String,
    val lineTexts: List<String>
)

private data class IndexedOcrStructuralSegment(
    val type: OcrTextStructuralSegmentType,
    val pageIndex: Int,
    val startBlockIndex: Int,
    val endBlockIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val confidence: Int,
    val reason: String,
    val blockKeys: List<String>
)
