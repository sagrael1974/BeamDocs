package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTypeModelFeatureExtractorTest {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )
    private val featureExtractor = DocumentTypeModelFeatureExtractor()

    @Test
    fun `feature vector should have stable contract length`() {
        val (text, candidateSet) = candidateSetFor(FIXTURE)

        val features = featureExtractor.extract(text, candidateSet)

        assertEquals(DocumentTypeModelConfig.FEATURE_LENGTH, features.size)
    }

    @Test
    fun `feature vector should be deterministic for the same document signals`() {
        val (text, candidateSet) = candidateSetFor(FIXTURE)

        val first = featureExtractor.extract(text, candidateSet)
        val second = featureExtractor.extract(text, candidateSet)

        assertEquals(first.size, second.size)
        first.indices.forEach { index ->
            assertEquals("Feature mismatch at $index", first[index], second[index], 0.0001f)
        }
    }

    @Test
    fun `feature vector should stay numeric and bounded`() {
        val (text, candidateSet) = candidateSetFor(FIXTURE)

        val features = featureExtractor.extract(text, candidateSet)

        assertTrue(features.all { it.isFinite() })
        assertTrue(features.all { it in -1f..1f })
    }

    @Test
    fun `selected type one hot section should follow model label order`() {
        val (text, candidateSet) = candidateSetFor(FIXTURE)

        val features = featureExtractor.extract(text, candidateSet)
        val selectedOffset = DocumentTypeModelConfig.labels.size
        val selectedFeatures = features
            .drop(selectedOffset)
            .take(DocumentTypeModelConfig.labels.size)

        assertEquals(1, selectedFeatures.count { it == 1f })
        val selectedIndex = selectedFeatures.indexOf(1f)
        assertEquals(candidateSet.selected.type, DocumentTypeModelConfig.labels[selectedIndex])
    }

    private fun candidateSetFor(ocr: String): Pair<OcrDocumentText, DocumentCandidateSet> {
        val text = textCleaner.cleanToDocumentText(ocr)
        val entities = entityReader.read(text).entities
        return text to candidateExtractor.extract(text, entities)
    }

    private companion object {
        private val FIXTURE = """
            Faktura VAT nr 2026/05/01
            Sprzedawca: SuperMarket Sp. z o.o.
            Data wystawienia: 14.05.2026
            Kwota do zaplaty: 150.00 PLN
        """.trimIndent()
    }
}
