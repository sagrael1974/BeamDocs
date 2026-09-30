package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRevisionTemplates
import com.rafaelpaula.beamdocs.testutils.common.quality.NameQualityCorpus
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Measurement, not a gate (plan R3a): how the closing-number rule meets the lines of the text
 * corpora. It counts, per corpus, the family-word lines that end in a word with a digit, by the
 * rule's verdict, and for the lines it leaves alone the digit count of the last word: what a
 * rule that cut unmarked numbers by their length would start cutting. Counts only; no line text.
 */
class NumberedHeaderShapeReportTest {

    @Test
    fun `report the shapes of numbered family lines per corpus`() {
        val corpora = linkedMapOf(
            "synthetic_text" to NameQualityCorpus.base.map { it.text },
            "synthetic_image" to (ImageSmokeCorpus.templates + ImageSmokeRevisionTemplates.templates).map { it.fixture.text },
            "redacted_documents" to redactedDocuments()
        )
        corpora.forEach { (name, texts) ->
            val lines = texts.flatMap { text -> text.lines().map(NamingTextKeys::display) }
                .filter { line -> line.isNotEmpty() && line.split(' ').last().any(Char::isDigit) }
                .filter(DocumentTitleVocabulary::hasFamilyWord)
            val cut = lines.filter { GenericDocumentHeaderGrammar.coreBeforeNumber(it) != null }
            val nameGuard = cut.count { TitleCandidateRefusals.coreMayNameAPerson(GenericDocumentHeaderGrammar.coreBeforeNumber(it)!!) }
            val genericCore = cut.count {
                GenericDocumentHeaderGrammar.classify(GenericDocumentHeaderGrammar.coreBeforeNumber(it)!!) !=
                    GenericDocumentHeaderGrammar.HeaderClass.NOT_GENERIC
            }
            // Lines the rule leaves alone, by the digits of their last word, when the words before it
            // would make a core (a family word, no digit).
            val uncutByDigits = (lines - cut.toSet())
                .filter { line ->
                    val core = line.split(' ').dropLast(1).joinToString(" ")
                    core.none(Char::isDigit) && DocumentTitleVocabulary.hasFamilyWord(core)
                }
                .groupingBy { it.split(' ').last().count(Char::isDigit) }
                .eachCount()
                .toSortedMap()
            println(
                "NUMBERED_HEADER_SHAPES corpus=$name documents=${texts.size} family_lines_ending_in_digit=${lines.size} " +
                    "cut=${cut.size} cut_generic_core=$genericCore cut_refused_by_name_guard=$nameGuard " +
                    "uncut_plausible_core_by_digits=$uncutByDigits"
            )
        }
        assertTrue(corpora.values.all { it.isNotEmpty() })
    }

    private fun redactedDocuments(): List<String> {
        val directory = File(javaClass.classLoader!!.getResource("document_intelligence")!!.toURI())
        return directory.listFiles { file -> file.extension == "txt" }!!.sortedBy { it.name }.map { it.readText(Charsets.UTF_8) }
    }
}
