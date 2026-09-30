package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Measurement, not a gate (plan R3d): what the text corpora can say about a header zone without
 * page geometry. Per corpus it counts
 * - family-word candidates the fifteen-line zone alone refuses, and how many of them would stand
 *   inside the zone if the letterhead data above them (address, person, date, payment, table
 *   lines) did not use it up;
 * - documents whose title is lost to a tie, and how many of those ties are between two lines that
 *   follow each other, with or without a cut number on one of them.
 * Counts and closed codes only; no line text. No rule reads this.
 */
class HeaderZoneShapeReportTest {

    private val extractor = DocumentTitleCandidateExtractor()
    private val cleaner = TextCleaner()

    @Test
    fun `report what the line limit and ties refuse per corpus`() {
        TitleShapeCorpora.all.forEach { (name, texts) ->
            var documentsPastLimit = 0
            var candidatesPastLimit = 0
            var limitOnly = 0
            var limitOnlyInsideWithoutData = 0
            var ties = 0
            var adjacentTies = 0
            var adjacentTiesWithCutNumber = 0
            val documentsByLines = sortedMapOf<Int, Int>()
            texts.forEach { text ->
                val document = cleaner.cleanToDocumentText(text)
                val lines = document.lines
                documentsByLines.merge(minOf(lines.size / 10 * 10, 60), 1, Int::plus)
                if (lines.size > TitleCandidateRefusals.HEADER_LINE_LIMIT) documentsPastLimit++
                val result = extractor.extract(document)
                result.candidates.forEach { candidate ->
                    val position = lines.indexOfFirst { it.lineIndex == candidate.firstLineIndex }
                    if (position < TitleCandidateRefusals.HEADER_LINE_LIMIT) return@forEach
                    candidatesPastLimit++
                    if (candidate.blocks != setOf(TitleBlockReason.BODY_ONLY)) return@forEach
                    limitOnly++
                    val textLinesAbove = lines.take(position)
                        .count { TitleLocalContext.kind(it.raw) == TitleLocalContext.LineKind.OTHER }
                    if (textLinesAbove < TitleCandidateRefusals.HEADER_LINE_LIMIT) limitOnlyInsideWithoutData++
                }
                if (result.abstention == TitleAbstention.AMBIGUOUS_CANDIDATES) {
                    ties++
                    val leaders = result.candidates.filter { it.isAdmitted }
                        .sortedByDescending { it.confidence?.value ?: 0f }
                        .take(2)
                    if (leaders.size == 2 && abs(leaders[0].firstLineIndex - leaders[1].firstLineIndex) == 1) {
                        adjacentTies++
                        if (leaders.any { TitleEvidence.NUMBER_CUT in it.evidence }) adjacentTiesWithCutNumber++
                    }
                }
            }
            println(
                "HEADER_ZONE_SHAPES corpus=$name documents=${texts.size} documents_by_lines=$documentsByLines " +
                    "documents_past_limit=$documentsPastLimit family_candidates_past_limit=$candidatesPastLimit " +
                    "refused_by_limit_only=$limitOnly inside_zone_without_letterhead_data=$limitOnlyInsideWithoutData " +
                    "ties=$ties adjacent_ties=$adjacentTies adjacent_ties_with_cut_number=$adjacentTiesWithCutNumber"
            )
        }
        assertTrue(TitleShapeCorpora.all.values.all { it.isNotEmpty() })
    }
}
