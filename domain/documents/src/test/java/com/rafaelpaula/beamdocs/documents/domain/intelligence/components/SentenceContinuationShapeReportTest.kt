package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Measurement, not a gate (plan R3b): how the sentence-continuation rule meets the lines of the
 * text corpora. Per corpus it counts the family-word lines that open in lowercase, and among them
 * those under a line that closes no sentence, by that line's word count: what each value of the
 * running-text threshold would refuse. Counts only; no line text.
 */
class SentenceContinuationShapeReportTest {

    @Test
    fun `report lowercase family lines by the line above them per corpus`() {
        TitleShapeCorpora.all.forEach { (name, texts) ->
            var familyLines = 0
            var lowercase = 0
            var underClosedLine = 0
            val underOpenLineByWords = sortedMapOf<Int, Int>()
            texts.forEach { text ->
                val lines = text.lines().map(NamingTextKeys::display).filter { it.isNotEmpty() }
                lines.forEachIndexed { index, line ->
                    if (!DocumentTitleVocabulary.hasFamilyWord(line)) return@forEachIndexed
                    familyLines++
                    if (!line.first().isLowerCase()) return@forEachIndexed
                    lowercase++
                    val above = lines.getOrNull(index - 1) ?: return@forEachIndexed
                    if (above.last() in SENTENCE_CLOSE) {
                        underClosedLine++
                    } else {
                        underOpenLineByWords.merge(TitleCandidateRefusals.words(above).size, 1, Int::plus)
                    }
                }
            }
            println(
                "SENTENCE_CONTINUATION_SHAPES corpus=$name documents=${texts.size} family_lines=$familyLines " +
                    "lowercase_opening=$lowercase under_closed_line=$underClosedLine " +
                    "under_open_line_by_words=$underOpenLineByWords"
            )
        }
        assertTrue(TitleShapeCorpora.all.values.all { it.isNotEmpty() })
    }

    private companion object {
        val SENTENCE_CLOSE = setOf('.', '!', '?', ':')
    }
}
