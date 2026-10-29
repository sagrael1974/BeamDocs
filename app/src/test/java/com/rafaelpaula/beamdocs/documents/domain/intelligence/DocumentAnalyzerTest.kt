package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.*
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryFolderSuggestion
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryTitleSignal
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentAnalyzerTest {

    private val textCleaner = TextCleaner()
    private val analyzer = createAnalyzer()

    @Test
    fun `should analyze approved document intelligence manifest fixtures`() {
        DocumentIntelligenceManifest.readApproved(javaClass).forEach { case ->
            val ocr = readFixture(case.fileName)
            val result = analyze(ocr, case.createdAtMillis)

            assertEquals("Type mismatch for ${case.caseId}", case.expectedType, result.documentType)
            assertEquals("Category mismatch for ${case.caseId}", case.expectedCategoryKey, result.documentType.categoryKey)

            case.expectedIssuer?.let { expectedIssuer ->
                val normalizedIssuer = normalizeForMatch(result.entities.issuer ?: "")
                val normalizedExpectedIssuer = normalizeForMatch(expectedIssuer)
                assertTrue("Issuer mismatch for ${case.caseId}: ${result.entities.issuer}", normalizedIssuer.contains(normalizedExpectedIssuer))
            }

            case.expectedTitle?.let { expectedTitle ->
                val normalizedTitle = normalizeForMatch(result.entities.documentTitle ?: "")
                assertTrue("Title mismatch for ${case.caseId}: ${result.entities.documentTitle}", normalizedTitle.contains(normalizeForMatch(expectedTitle)))
            }

            if (case.requiresNoDate) {
                assertNull("Date should be empty for ${case.caseId}: ${result.entities.date}", result.entities.date)
            } else {
                case.expectedDate?.let { expectedDate ->
                    assertEquals("Date mismatch for ${case.caseId}", expectedDate, result.entities.date)
                }
            }

            val normalizedName = normalizeForMatch(result.suggestedName.orEmpty())
            case.nameMustContain.forEach { part ->
                assertTrue("Suggested name should contain '$part' for ${case.caseId}: ${result.suggestedName}", normalizedName.contains(normalizeForMatch(part)))
            }
            case.nameMustNotContain.forEach { part ->
                assertTrue("Suggested name should NOT contain '$part' for ${case.caseId}: ${result.suggestedName}", !normalizedName.contains(normalizeForMatch(part)))
            }

            case.minConfidence?.let { minConfidence ->
                assertTrue("Confidence too low for ${case.caseId}: ${result.confidence.overall}", result.confidence.overall >= minConfidence)
            }
            case.maxConfidence?.let { maxConfidence ->
                assertTrue("Confidence too high for ${case.caseId}: ${result.confidence.overall}", result.confidence.overall <= maxConfidence)
            }
        }
    }

    private fun normalizeForMatch(text: String): String {
        return java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("ł", "l")
    }

    @Test
    fun `should analyze real-world invoice sample`() {
        val ocr = """
            Faktura VAT nr 2026/05/01
            Sprzedawca: SuperMarket Sp. z o.o.
            Data wystawienia: 14.05.2026
            Kwota do zapłaty: 150.00 PLN
        """.trimIndent()
        
        val result = analyze(ocr, 0L)
        
        assertEquals(DocumentType.INVOICE, result.documentType)
        assertEquals("SuperMarket Sp. z o.o.", result.entities.issuer)
        assertTrue("Date mismatch: ${result.entities.date}", result.entities.date?.contains("2026-05-14") == true)
        assertTrue("Name should contain issuer", result.suggestedName.orEmpty().contains("SuperMarket"))
        assertFalse("Name should not contain date", result.suggestedName.orEmpty().contains("2026"))
        assertTrue("Confidence too low: ${result.confidence.overall}", result.confidence.overall >= 0.5f)
    }

    @Test
    fun `should not turn generic document with issuer date and amount into confident smart result`() {
        val result = analyze(readFixture("other_with_issuer_date_amount.txt"), 0L)

        assertEquals(DocumentType.OTHER, result.documentType)
        assertTrue(
            "Generic document should stay below visible suggestion threshold, was ${result.confidence.overall}",
            result.confidence.overall < 0.4f
        )
    }

    @Test
    fun `should suggest official warning name instead of bank name for German fine notice`() {
        val result = analyze(
            """
                LAND BRANDENBURG
                Zentrale Bußgeldstelle
                Verwarnung mit Anhörung
                Herr Max Muster
                Tatvorwurf: Geschwindigkeitsüberschreitung
                Verwarnungsgeld von 40,00 EUR
                Bankverbindung
                IBAN DE00 0000 0000 0000 0000 00
                Kreditinstitut DEUTSCHE BUNDESBANK
            """.trimIndent(),
            0L
        )

        assertEquals(DocumentType.OFFICIAL_LETTER, result.documentType)
        assertTrue("Suggested name should use warning title: ${result.suggestedName}", result.suggestedName.orEmpty().contains("Verwarnung"))
        assertTrue("Suggested name should not use generic bank name: ${result.suggestedName}", !result.suggestedName.orEmpty().contains("Bank"))
    }

    @Test
    fun `should suggest official payment notice name instead of bank folder for parking notice`() {
        val result = analyze(
            """
                PARKRAUM SERVICE
                Zahlungsaufforderung
                Datum: 03.06.2026
                Tatvorwurf: Parken ohne Parkscheibe
                Vertragsstrafe/Kontrollentgelt: 36,00 EUR
                zahlbar innerhalb 7 Tagen
                Bankverbindung
                IBAN DE00 0000 0000 0000 0000 00
            """.trimIndent(),
            0L
        )

        assertEquals(DocumentType.OFFICIAL_LETTER, result.documentType)
        assertTrue(
            "Suggested name should use payment notice title: ${result.suggestedName}",
            result.suggestedName.orEmpty().contains("Zahlungsaufforderung")
        )
        assertTrue("Suggested name should not use generic bank name: ${result.suggestedName}", !result.suggestedName.orEmpty().contains("Bank"))
    }

    @Test
    fun `correction memory boost promotes eligible medium recognition to high`() = runTest {
        val ocr = """
            Faktura VAT
            NIP 5210000000
            Data wystawienia 14.05.2026
        """.trimIndent()
        val baseline = analyze(ocr, 0L)
        val correctionMemoryRepository = BoostingCorrectionMemoryRepository()
        val boostedAnalyzer = createAnalyzer(correctionMemoryRepository)

        val boosted = boostedAnalyzer.analyzeWithCorrectionMemory(
            DocumentAnalysisRequest(
                ocrText = textCleaner.cleanToDocumentText(ocr),
                createdAtMillis = 0L
            )
        )

        assertEquals(SuggestionStrength.MEDIUM, baseline.recognitionStrength)
        assertEquals(SuggestionStrength.HIGH, boosted.recognitionStrength)
        assertEquals(DocumentType.INVOICE, boosted.recognitionSuggestedType)
        assertEquals(DocumentType.INVOICE, correctionMemoryRepository.requests.single().candidateType)
        assertEquals(boosted.analysisSignalFingerprint, correctionMemoryRepository.requests.single().signalFingerprint?.value)
    }

    @Test
    fun `a caller cancelled during the boost lookup is not analysed on without the boost`() = runTest {
        val analyzer = createAnalyzer(
            BoostingCorrectionMemoryRepository(beforeBoost = {
                currentCoroutineContext().job.cancel()
                throw IllegalStateException("store closed")
            })
        )
        var result: DocumentAnalysisResult? = null
        var escaped: Throwable? = null

        launch {
            try {
                result = analyzer.analyzeWithCorrectionMemory(boostableRequest())
            } catch (cancellation: CancellationException) {
                escaped = cancellation
                throw cancellation
            }
        }.join()

        assertNull(result)
        assertTrue(escaped is CancellationException)
    }

    @Test
    fun `a failed boost lookup analyses without the boost`() = runTest {
        val analyzer = createAnalyzer(
            BoostingCorrectionMemoryRepository(beforeBoost = { throw IllegalStateException("store closed") })
        )

        val result = analyzer.analyzeWithCorrectionMemory(boostableRequest())

        assertEquals(SuggestionStrength.MEDIUM, result.recognitionStrength)
    }

    @Test
    fun `a cancellation that is not the caller's analyses without the boost`() = runTest {
        val analyzer = createAnalyzer(
            BoostingCorrectionMemoryRepository(beforeBoost = { throw CancellationException("lookup job cancelled elsewhere") })
        )

        val result = analyzer.analyzeWithCorrectionMemory(boostableRequest())

        assertEquals(SuggestionStrength.MEDIUM, result.recognitionStrength)
        assertTrue(currentCoroutineContext().isActive)
    }

    private fun boostableRequest(): DocumentAnalysisRequest =
        DocumentAnalysisRequest(
            ocrText = textCleaner.cleanToDocumentText(
                """
                    Faktura VAT
                    NIP 5210000000
                    Data wystawienia 14.05.2026
                """.trimIndent()
            ),
            createdAtMillis = 0L
        )

    private fun readFixture(name: String): String {
        return DocumentIntelligenceManifest.readFixture(javaClass, name)
    }

    private fun analyze(ocrText: String, createdAtMillis: Long): DocumentAnalysisResult =
        analyzer.analyze(
            DocumentAnalysisRequest(
                ocrText = textCleaner.cleanToDocumentText(ocrText),
                createdAtMillis = createdAtMillis
            )
        )

    private fun createAnalyzer(
        correctionMemoryRepository: CorrectionMemoryRepository? = null
    ): DocumentAnalyzer =
        DocumentAnalyzer(
            OcrTextEntityReader.default(),
            DocumentCandidateExtractor(
                DocumentTypeClassifier(),
                DocumentEntityExtractor()
            ),
            DocumentUnderstandingEngine(
                ConfidenceScorer(),
                DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
            ),
            NoOpDocumentTypeModelClassifier(),
            correctionMemoryRepository = correctionMemoryRepository
        )

    private data class TypeBoostRequest(
        val analysisType: String?,
        val issuer: String?,
        val signalFingerprint: CorrectionMemorySignalFingerprint?,
        val candidateType: DocumentType?,
        val confidence: Float?
    )

    private class BoostingCorrectionMemoryRepository(
        private val beforeBoost: suspend () -> Unit = {}
    ) : CorrectionMemoryRepository {
        val requests = mutableListOf<TypeBoostRequest>()

        override suspend fun recordCorrection(
            analysisType: String?,
            issuer: String?,
            targetKind: String,
            targetKey: String?,
            confidence: Float?
        ) = Unit

        override suspend fun recordFolderCorrection(
            analysisType: String?,
            issuer: String?,
            folderId: Long?,
            confidence: Float?
        ) = Unit

        override suspend fun recordTitleCorrection(
            analysisType: String?,
            issuer: String?,
            title: String?,
            confidence: Float?
        ) = Unit

        override suspend fun recordDocumentTypeCorrection(
            analysisType: String?,
            issuer: String?,
            signalFingerprint: CorrectionMemorySignalFingerprint?,
            correctedType: DocumentType?,
            confidence: Float?
        ) = Unit

        override suspend fun getPreferredFolderForAnalysis(
            analysisType: String?,
            issuer: String?,
            confidence: Float?
        ): CorrectionMemoryFolderSuggestion? = null

        override suspend fun getTitleMemorySignal(
            analysisType: String?,
            issuer: String?,
            title: String?,
            confidence: Float?,
            analysisDate: String?,
            createdAtMillis: Long?
        ): CorrectionMemoryTitleSignal? = null

        override suspend fun getDocumentTypeBoost(
            analysisType: String?,
            issuer: String?,
            signalFingerprint: CorrectionMemorySignalFingerprint?,
            candidateType: DocumentType?,
            confidence: Float?
        ): CorrectionMemoryTypeBoost? {
            beforeBoost()
            requests += TypeBoostRequest(
                analysisType = analysisType,
                issuer = issuer,
                signalFingerprint = signalFingerprint,
                candidateType = candidateType,
                confidence = confidence
            )
            return signalFingerprint?.let { fingerprint ->
                candidateType?.let { type ->
                    CorrectionMemoryTypeBoost(
                        targetType = type,
                        signalFingerprint = fingerprint,
                        positiveCount = 3,
                        negativeCount = 0,
                        score = 75,
                        scoreGap = 75,
                        sourceRuleId = "type-rule-1"
                    )
                }
            }
        }

        override suspend fun hasCorrectionsForIssuer(issuer: String?): Boolean = false
        override suspend fun forgetCorrectionsForIssuer(issuer: String?) = Unit
        override suspend fun demoteRule(ruleId: String?, reason: String?) = Unit
        override suspend fun pruneWeakRules(now: Long) = Unit
    }
}
