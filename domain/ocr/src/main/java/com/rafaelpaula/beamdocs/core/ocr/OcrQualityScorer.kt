package com.rafaelpaula.beamdocs.core.ocr

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object OcrQualityScorer {

    fun scorePage(
        pageIndex: Int,
        source: OcrExtractionSource,
        text: String,
        blockCount: Int,
        lineCount: Int,
        usedPreprocessFallback: Boolean,
        failed: Boolean = false
    ): OcrPageQuality {
        if (failed) {
            return OcrPageQuality(
                pageIndex = pageIndex,
                source = source,
                score = 0,
                band = OcrQualityBand.LOW,
                charCount = 0,
                wordCount = 0,
                blockCount = blockCount,
                lineCount = lineCount,
                usedPreprocessFallback = usedPreprocessFallback,
                reason = OcrQualityReason.PAGE_FAILED
            )
        }

        val meaningfulChars = text.count(Char::isLetterOrDigit)
        val words = text.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }
        val structureScore = when {
            lineCount >= 4 && blockCount >= 2 -> 25
            lineCount >= 2 -> 16
            lineCount == 1 -> 8
            else -> 0
        }
        val textScore = when {
            meaningfulChars >= 160 && words >= 18 -> 60
            meaningfulChars >= 64 && words >= 8 -> 48
            meaningfulChars >= 32 && words >= 4 -> 28
            meaningfulChars >= 12 && words >= 2 -> 14
            else -> 0
        }
        val sourceScore = if (source == OcrExtractionSource.NATIVE_PDF_TEXT) 15 else 10
        val score = (textScore + structureScore + sourceScore).coerceIn(0, 100)
        val band = when {
            score >= HIGH_SCORE -> OcrQualityBand.HIGH
            score >= MEDIUM_SCORE -> OcrQualityBand.MEDIUM
            else -> OcrQualityBand.LOW
        }

        return OcrPageQuality(
            pageIndex = pageIndex,
            source = source,
            score = score,
            band = band,
            charCount = meaningfulChars,
            wordCount = words,
            blockCount = blockCount,
            lineCount = lineCount,
            usedPreprocessFallback = usedPreprocessFallback,
            reason = reasonFor(
                band = band,
                meaningfulChars = meaningfulChars,
                words = words,
                lineCount = lineCount,
                usedPreprocessFallback = usedPreprocessFallback
            )
        )
    }

    fun summarize(pages: List<OcrPageQuality>): OcrQualitySummary {
        if (pages.isEmpty()) {
            return OcrQualitySummary(
                version = QUALITY_SUMMARY_VERSION,
                overallScore = 0,
                overallBand = OcrQualityBand.LOW,
                lowQualityPageCount = 0,
                preprocessFallbackPageCount = 0,
                pages = emptyList()
            )
        }

        val overallScore = pages.map { it.score }.average().toInt()
        val overallBand = when {
            overallScore >= HIGH_SCORE -> OcrQualityBand.HIGH
            overallScore >= MEDIUM_SCORE -> OcrQualityBand.MEDIUM
            else -> OcrQualityBand.LOW
        }
        return OcrQualitySummary(
            version = QUALITY_SUMMARY_VERSION,
            overallScore = overallScore,
            overallBand = overallBand,
            lowQualityPageCount = pages.count { it.band == OcrQualityBand.LOW },
            preprocessFallbackPageCount = pages.count { it.usedPreprocessFallback },
            pages = pages
        )
    }

    fun encode(summary: OcrQualitySummary): String =
        Json.encodeToString(JsonObject.serializer(), summary.toJsonObject())

    private fun reasonFor(
        band: OcrQualityBand,
        meaningfulChars: Int,
        words: Int,
        lineCount: Int,
        usedPreprocessFallback: Boolean
    ): OcrQualityReason = when {
        usedPreprocessFallback && band != OcrQualityBand.LOW -> OcrQualityReason.PREPROCESS_FALLBACK_IMPROVED
        meaningfulChars < 12 || words < 2 -> OcrQualityReason.TOO_LITTLE_TEXT
        lineCount <= 1 && band == OcrQualityBand.LOW -> OcrQualityReason.WEAK_STRUCTURE
        else -> OcrQualityReason.OK
    }

    private fun OcrQualitySummary.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "version" to JsonPrimitive(version),
                "overallScore" to JsonPrimitive(overallScore),
                "overallBand" to JsonPrimitive(overallBand.name),
                "lowQualityPageCount" to JsonPrimitive(lowQualityPageCount),
                "preprocessFallbackPageCount" to JsonPrimitive(preprocessFallbackPageCount),
                "pages" to JsonArray(pages.map { it.toJsonObject() })
            )
        )

    private fun OcrPageQuality.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "pageIndex" to JsonPrimitive(pageIndex),
                "source" to JsonPrimitive(source.name),
                "score" to JsonPrimitive(score),
                "band" to JsonPrimitive(band.name),
                "charCount" to JsonPrimitive(charCount),
                "wordCount" to JsonPrimitive(wordCount),
                "blockCount" to JsonPrimitive(blockCount),
                "lineCount" to JsonPrimitive(lineCount),
                "usedPreprocessFallback" to JsonPrimitive(usedPreprocessFallback),
                "reason" to JsonPrimitive(reason.name)
            )
        )

    private const val QUALITY_SUMMARY_VERSION = 1
    private const val HIGH_SCORE = 75
    private const val MEDIUM_SCORE = 45
}

data class OcrQualitySummary(
    val version: Int,
    val overallScore: Int,
    val overallBand: OcrQualityBand,
    val lowQualityPageCount: Int,
    val preprocessFallbackPageCount: Int,
    val pages: List<OcrPageQuality>
)

data class OcrPageQuality(
    val pageIndex: Int,
    val source: OcrExtractionSource,
    val score: Int,
    val band: OcrQualityBand,
    val charCount: Int,
    val wordCount: Int,
    val blockCount: Int,
    val lineCount: Int,
    val usedPreprocessFallback: Boolean,
    val reason: OcrQualityReason
)

enum class OcrQualityBand {
    HIGH,
    MEDIUM,
    LOW
}

enum class OcrQualityReason {
    OK,
    TOO_LITTLE_TEXT,
    WEAK_STRUCTURE,
    PAGE_FAILED,
    PREPROCESS_FALLBACK_IMPROVED
}
