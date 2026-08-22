package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteRtDocumentTypeModelClassifierTest {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )
    private val featureExtractor = DocumentTypeModelFeatureExtractor()

    @Test
    fun `should map runtime output to shadow model signal`() {
        val classifier = LiteRtDocumentTypeModelClassifier(
            featureExtractor = featureExtractor,
            runtime = FixedOutputRuntime(DocumentType.INVOICE, confidence = 0.82f)
        )
        val (text, candidateSet) = candidateSetFor(INVOICE_FIXTURE)

        val signal = classifier.classify(text, candidateSet)

        assertNotNull(signal)
        requireNotNull(signal)
        assertEquals(DocumentType.INVOICE, signal.suggestedType)
        assertEquals(DocumentTypeModelConfig.MODEL_VERSION, signal.modelVersion)
        assertEquals(ModelUnderstandingMode.SHADOW, signal.mode)
        assertTrue(signal.confidence in 0f..1f)
        assertTrue(signal.confidence.isFinite())
        assertTrue((signal.inferenceLatencyMillis ?: -1.0) >= 0.0)
    }

    @Test
    fun `should return null when runtime output has unexpected label count`() {
        val classifier = LiteRtDocumentTypeModelClassifier(
            featureExtractor = featureExtractor,
            runtime = RawOutputRuntime(floatArrayOf(1f))
        )
        val (text, candidateSet) = candidateSetFor(INVOICE_FIXTURE)

        assertNull(classifier.classify(text, candidateSet))
    }

    @Test
    fun `should return null when runtime is unavailable`() {
        val classifier = LiteRtDocumentTypeModelClassifier(
            featureExtractor = featureExtractor,
            runtime = UnavailableRuntime
        )
        val (text, candidateSet) = candidateSetFor(INVOICE_FIXTURE)

        assertNull(classifier.classify(text, candidateSet))
        assertTrue(!classifier.runtimeAvailable)
    }

    @Test
    fun `should keep model tensor contract derived from config`() {
        val runtime = CapturingRuntime(DocumentType.RECEIPT)
        val classifier = LiteRtDocumentTypeModelClassifier(featureExtractor, runtime)
        val (text, candidateSet) = candidateSetFor(INVOICE_FIXTURE)

        classifier.classify(text, candidateSet)

        assertEquals(DocumentTypeModelConfig.FEATURE_LENGTH, runtime.lastInputSize)
        assertEquals(DocumentTypeModelConfig.labels.size, runtime.outputSize)
    }

    private fun candidateSetFor(ocr: String): Pair<OcrDocumentText, DocumentCandidateSet> {
        val text = textCleaner.cleanToDocumentText(ocr)
        val entities = entityReader.read(text).entities
        return text to candidateExtractor.extract(text, entities)
    }

    private class FixedOutputRuntime(
        private val type: DocumentType,
        private val confidence: Float
    ) : DocumentTypeModelRuntime {
        override val runtimeAvailable: Boolean = true

        override fun run(features: FloatArray): FloatArray =
            FloatArray(DocumentTypeModelConfig.labels.size).also { output ->
                output[DocumentTypeModelConfig.labels.indexOf(type)] = confidence
            }
    }

    private class RawOutputRuntime(
        private val output: FloatArray
    ) : DocumentTypeModelRuntime {
        override val runtimeAvailable: Boolean = true
        override fun run(features: FloatArray): FloatArray = output
    }

    private object UnavailableRuntime : DocumentTypeModelRuntime {
        override val runtimeAvailable: Boolean = false
        override fun run(features: FloatArray): FloatArray? = null
    }

    private class CapturingRuntime(
        private val type: DocumentType
    ) : DocumentTypeModelRuntime {
        override val runtimeAvailable: Boolean = true
        var lastInputSize: Int = 0
            private set
        val outputSize: Int = DocumentTypeModelConfig.labels.size

        override fun run(features: FloatArray): FloatArray {
            lastInputSize = features.size
            return FloatArray(outputSize).also { output ->
                output[DocumentTypeModelConfig.labels.indexOf(type)] = 0.7f
            }
        }
    }

    private companion object {
        private val INVOICE_FIXTURE = """
            Faktura VAT nr 2026/05/01
            Sprzedawca: SuperMarket Sp. z o.o.
            Data wystawienia: 14.05.2026
            Kwota do zaplaty: 150.00 PLN
        """.trimIndent()
    }
}
