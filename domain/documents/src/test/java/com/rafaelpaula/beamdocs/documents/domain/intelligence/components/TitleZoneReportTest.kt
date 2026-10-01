package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.naming.NameQualityObserver
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityEvaluation
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityResult
import com.rafaelpaula.beamdocs.testutils.common.quality.TitleZoneFamilies
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Measurement, not a gate (plan Z4): how today's header zone and tie handling name the
 * [TitleZoneFamilies] letters, per family and split, and why. Per fixture it prints the title
 * line's position, its refusal codes, the extractor's abstention and the kinds of the lines above
 * it. Closed codes and counts only. Leaks are asserted; the other numbers are recorded.
 */
class TitleZoneReportTest {

    private val observer = NameQualityObserver()
    private val extractor = DocumentTitleCandidateExtractor()
    private val cleaner = TextCleaner()

    @Test
    fun `report how the header zone names long letters`() {
        val rows = TitleZoneFamilies.fixtures.map { QualityEvaluation.evaluateName(it, observer.observe(it)) }
        rows.groupBy { it.fixture.familyId to it.fixture.split }.forEach { (key, group) ->
            val results = group.groupingBy { it.result }.eachCount().toSortedMap()
            println("TITLE_ZONE family=${key.first} split=${key.second} cases=${group.size} results=$results")
        }
        rows.forEach { row ->
            val document = cleaner.cleanToDocumentText(row.fixture.text)
            val lines = document.lines
            val extraction = extractor.extract(document)
            val title = row.fixture.title
            val position = title?.let { value -> lines.indexOfFirst { it.raw.trim() == value } } ?: -1
            val kinds = lines.take(position.coerceAtLeast(0)).groupingBy { TitleLocalContext.kind(it.raw).name }
                .eachCount().toSortedMap()
            val candidates = extraction.candidates.joinToString(";") { candidate ->
                val at = lines.indexOfFirst { it.lineIndex == candidate.firstLineIndex }
                "pos=$at admitted=${candidate.isAdmitted} score=${candidate.confidence?.value} blocks=${candidate.blocks.sorted()}"
            }
            println(
                "TITLE_ZONE_ROW id=${row.fixture.id} result=${row.result} actual=${row.actualCode} " +
                    "title_pos=$position kinds_above=$kinds abstention=${extraction.abstention} candidates=[$candidates]"
            )
        }
        assertEquals(emptyList<String>(), rows.filter { it.result == QualityResult.UNSAFE_LEAK }.map { it.fixture.id })
    }
}
