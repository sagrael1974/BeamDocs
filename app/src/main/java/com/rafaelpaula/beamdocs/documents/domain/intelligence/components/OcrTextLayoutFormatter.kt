package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayout
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayoutLine
import javax.inject.Inject

class OcrTextLayoutFormatter @Inject constructor() {

    fun format(rawText: String): OcrTextLayout {
        val blocks = mutableListOf<List<RawLayoutLine>>()
        val currentBlock = mutableListOf<RawLayoutLine>()

        rawText.lineSequence().forEachIndexed { index, rawLine ->
            val line = rawLine.trimEnd()
            if (line.isBlank()) {
                if (currentBlock.isNotEmpty()) {
                    blocks += currentBlock.toList()
                    currentBlock.clear()
                }
            } else {
                currentBlock += RawLayoutLine(text = line.trimStart(), sourceLineIndex = index)
            }
        }

        if (currentBlock.isNotEmpty()) {
            blocks += currentBlock.toList()
        }

        return blocks.toLayout()
    }

    fun format(documentText: OcrDocumentText): OcrTextLayout {
        val hasStructuredBlocks = documentText.lines.any { it.blockIndex != null || it.pageIndex != null }
        if (!hasStructuredBlocks) {
            return format(documentText.rawText)
        }

        return documentText.lines
            .filter { it.raw.isNotBlank() }
            .groupBy { StructuredBlockKey(pageIndex = it.pageIndex, blockIndex = it.blockIndex) }
            .values
            .map { blockLines ->
                blockLines.map { line ->
                    RawLayoutLine(text = line.raw.trim(), sourceLineIndex = line.lineIndex)
                }
            }
            .filter { it.isNotEmpty() }
            .toLayout()
    }

    private fun List<List<RawLayoutLine>>.toLayout(): OcrTextLayout {
        val layoutBlocks = mutableListOf<OcrTextBlock>()
        val plainText = StringBuilder()

        forEachIndexed { blockIndex, blockLines ->
            if (plainText.isNotEmpty()) {
                plainText.append("\n\n")
            }

            val blockStart = plainText.length
            val layoutLines = blockLines.mapIndexed { lineIndex, rawLine ->
                if (lineIndex > 0) {
                    plainText.append('\n')
                }
                val lineStart = plainText.length
                plainText.append(rawLine.text)
                OcrTextLayoutLine(
                    text = rawLine.text,
                    sourceLineIndex = rawLine.sourceLineIndex,
                    startOffset = lineStart,
                    endOffset = plainText.length
                )
            }

            layoutBlocks += OcrTextBlock(
                blockIndex = blockIndex,
                lines = layoutLines,
                startOffset = blockStart,
                endOffset = plainText.length
            )
        }

        return OcrTextLayout(
            blocks = layoutBlocks,
            plainText = plainText.toString()
        )
    }

    private data class RawLayoutLine(
        val text: String,
        val sourceLineIndex: Int?
    )

    private data class StructuredBlockKey(
        val pageIndex: Int?,
        val blockIndex: Int?
    )
}
