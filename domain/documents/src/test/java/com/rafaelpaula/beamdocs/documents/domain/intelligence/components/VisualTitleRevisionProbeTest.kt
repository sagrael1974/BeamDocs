package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRevisionTemplates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Candidate/refusal replay of synthetic text, separate from device recognition measurements. */
class VisualTitleRevisionProbeTest {
    @Test
    fun `report candidates and refusals without changing the naming rules`() {
        ImageSmokeRevisionTemplates.templates.forEach { template ->
            val text = TextCleaner().cleanToDocumentText(template.fixture.text)
            val result = DocumentTitleCandidateExtractor().extract(text)
            println("R0 ${template.id} title=${result.title} abstention=${result.abstention} " +
                "candidates=${result.candidates.map { it.text to it.blocks }}")
            if (template.id.contains("correction")) {
                // R3a: the number no longer refuses the header; the buyer label right above it still does.
                assertEquals(setOf(TitleBlockReason.RECIPIENT_CONTEXT), result.candidates.single().blocks)
            }
        }
    }

    @Test
    fun `changing the height of one isolated candidate does not change its score`() {
        val text = TextCleaner().cleanToDocumentText("Lunaro Bank AG\nKreditkartenabrechnung\nGesamtbetrag: EUR 1284,50")
        fun extract(height: Float) = DocumentTitleCandidateExtractor().extract(text.copy(
            lines = text.lines.mapIndexed { index, line ->
                line.copy(pageIndex = 0, blockIndex = index,
                    bounds = OcrRelativeBounds(0.1f, 0.1f + index * 0.08f, 0.8f,
                        0.1f + index * 0.08f + if (index == 1) height else 0.01f))
            }
        ))
        val small = extract(0.015f)
        val large = extract(0.04f)
        assertEquals(small.title, large.title)
        assertEquals(small.confidence, large.confidence)
    }
}
