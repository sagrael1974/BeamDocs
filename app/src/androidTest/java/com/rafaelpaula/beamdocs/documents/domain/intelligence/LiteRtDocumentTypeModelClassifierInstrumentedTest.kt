package com.rafaelpaula.beamdocs.documents.domain.intelligence

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import timber.log.Timber

@RunWith(AndroidJUnit4::class)
class LiteRtDocumentTypeModelClassifierInstrumentedTest {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    @Test
    fun nativeRuntimeShouldProduceShadowSignalWithoutChangingRuleDecision() {
        if (Timber.forest().isEmpty()) {
            Timber.plant(Timber.DebugTree())
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val classifier = LiteRtDocumentTypeModelClassifier(
            context,
            DocumentTypeModelFeatureExtractor()
        )
        val text = textCleaner.cleanToDocumentText(INVOICE_FIXTURE)
        val entities = entityReader.read(text).entities
        val candidateSet = candidateExtractor.extract(text, entities)

        val signal = classifier.classify(text, candidateSet)
        val understanding = understandingEngine.understand(
            candidateSet = candidateSet,
            createdAtMillis = 0L,
            modelSignal = signal
        )

        assertTrue("LiteRT runtime should stay available", classifier.runtimeAvailable)
        assertNotNull(signal)
        requireNotNull(signal)
        assertTrue(signal.confidence in 0f..1f)
        assertTrue((signal.inferenceLatencyMillis ?: -1.0) >= 0.0)
        assertEquals(DocumentType.INVOICE, understanding.analysis.documentType)
        assertEquals(candidateSet.selected.type, understanding.analysis.documentType)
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
