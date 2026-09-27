package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.documents.domain.intelligence.ConfidenceBreakdown
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisRequest
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalysisResult
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentEntities
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentUnderstandingEngine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNameDecision
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.naming.SuppressionPolicyResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pre-save S3: the header shows only what the shared naming decision allows. The header texts run
 * through the release analysis (entities, candidates, understanding), so the privacy checks proven
 * here are the shared ones that replaced the header's own filter.
 */
class PreSaveHeaderProposalTest {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    @Test
    fun `a bank statement title the old header filter hid is offered with its folder`() {
        listOf(
            "en" to "Account statement",
            // 17 letters and no space: the old filter took it for an identifier.
            "nl" to "Rekeningafschrift"
        ).forEach { (language, title) ->
            val result = header(language, "Corvane Bank", title, "Issue date: 2026-03-14", "Jordan Pellow")

            assertEquals(language, PreSaveHeaderRecognitionStatus.READY, result.status)
            assertEquals(language, DocumentType.BANK.name, result.documentType)
            assertEquals(language, title, result.safeSuggestedName)
            assertEquals(language, DocumentType.BANK.categoryKey, result.safeProposedFolderName)
        }
    }

    @Test
    fun `a stand-alone title from S2 still names a header without a type`() {
        val result = header("pl", "Brightmoor GmbH", "Świadectwo pracy", "Anna Testowska")

        assertEquals(PreSaveHeaderRecognitionStatus.READY, result.status)
        assertEquals("Świadectwo pracy", result.safeSuggestedName)
        assertNull(result.documentType)
        assertNull(result.safeProposedFolderName)
    }

    @Test
    fun `values the old header filter caught stay out of the name through the shared policy`() {
        listOf(
            "DE89 3704 0044 0532 0130 00",
            "jordan.pellow@example.com",
            "1.284,50 EUR",
            "1284,50 €",
            "125,00 zł",
            "PESEL 90010112345",
            "MRN 4471920",
            "SSN 123-45-6789",
            "Jordan Pellow"
        ).forEach { value ->
            val result = header("en", "Corvane Bank", "Account statement $value", "Issue date: 2026-03-14")
            val name = result.safeSuggestedName.orEmpty()

            assertFalse("$value leaked into ${result.status}", name.contains(value, ignoreCase = true))
            assertFalse(value, name.contains(value.filter(Char::isDigit).takeIf { it.length >= 4 } ?: value))
        }
    }

    @Test
    fun `a recipient line read as the issuer does not name the header`() {
        val result = header("en", "VAT Invoice", "Bill to: Jordan Pellow", "Invoice date: 2026-03-14")
        val name = result.safeSuggestedName.orEmpty()

        assertFalse(name, name.contains("Pellow"))
        assertEquals(DocumentType.INVOICE.categoryKey, result.safeProposedFolderName)
    }

    @Test
    fun `a title longer than the old header limit is never shown past the shared length limit`() {
        val title = "Account statement for the joint household savings and everyday current accounts"
        assertTrue(title.length > 72)

        val name = header("en", "Corvane Bank", title, "Issue date: 2026-03-14").safeSuggestedName

        assertTrue(name.orEmpty(), name == null || name.length <= 50)
    }

    @Test
    fun `a medical header shows neither its title nor the patient`() {
        val result = header("pl", "Szpital Miejski", "Karta informacyjna leczenia szpitalnego", "Pacjent: Anna Testowska")
        val name = result.safeSuggestedName.orEmpty()

        assertFalse(name, name.contains("Karta", ignoreCase = true))
        assertFalse(name, name.contains("Testowska", ignoreCase = true))
    }

    @Test
    fun `a typed header without a shared name keeps its folder and stays ready`() {
        val result = PreSaveHeaderProposal.of(analysis(name = null, type = DocumentType.INVOICE), CreatedAt)

        assertEquals(PreSaveHeaderRecognitionStatus.READY, result.status)
        assertNull(result.safeSuggestedName)
        assertEquals(DocumentType.INVOICE.categoryKey, result.safeProposedFolderName)
        assertTrue(result.hasSuggestion)
    }

    @Test
    fun `a generic label chosen by the shared decision is shown`() {
        val result = PreSaveHeaderProposal.of(
            analysis(name = "Rechnung", type = DocumentType.INVOICE, basis = SuggestedNameBasis.GENERIC_TYPE),
            CreatedAt
        )

        assertEquals("Rechnung", result.safeSuggestedName)
    }

    @Test
    fun `a typed header whose shared name belongs to another type shows no type label instead`() {
        val result = PreSaveHeaderProposal.of(
            analysis(name = "Scan", type = DocumentType.OTHER, modelType = DocumentType.INVOICE),
            CreatedAt
        )

        assertEquals(PreSaveHeaderRecognitionStatus.READY, result.status)
        assertEquals(DocumentType.INVOICE.name, result.documentType)
        assertNull(result.safeSuggestedName)
        assertEquals(DocumentType.INVOICE.categoryKey, result.safeProposedFolderName)
    }

    @Test
    fun `a header without a type or a stand-alone name has no suggestion at all`() {
        val result = PreSaveHeaderProposal.of(analysis(name = "Brightmoor", type = DocumentType.OTHER), CreatedAt)

        assertEquals(PreSaveHeaderRecognitionStatus.NO_SIGNAL, result.status)
        assertFalse(result.hasSuggestion)
    }

    private fun header(language: String, vararg lines: String): PreSaveHeaderRecognitionResult {
        val text = textCleaner.cleanToDocumentText(lines.joinToString("\n"))
        val request = DocumentAnalysisRequest(ocrText = text, createdAtMillis = CreatedAt, nameLanguage = language)
        val candidates = candidateExtractor.extract(
            text = request.ocrText,
            detectedEntities = entityReader.read(request.ocrText).entities,
            detectedLanguage = request.detectedLanguage
        )
        val analysis = understandingEngine.understand(
            candidateSet = candidates,
            namingMode = DocumentNamingMode.PRIVATE,
            nameLanguage = language
        ).analysis
        return PreSaveHeaderProposal.of(analysis, CreatedAt)
    }

    private fun analysis(
        name: String?,
        type: DocumentType,
        basis: SuggestedNameBasis = SuggestedNameBasis.ISSUER,
        modelType: DocumentType? = null
    ) = DocumentAnalysisResult(
        suggestedName = name,
        nameDecision = DocumentNameDecision(
            mode = DocumentNamingMode.PRIVATE,
            suggestedName = name,
            privacySafety = PrivacySafetyScore(1f, PrivacySafetyBand.HIGH),
            semanticConfidence = SemanticConfidenceScore(1f, SemanticConfidenceBand.HIGH),
            suppression = SuppressionPolicyResult(finalPrivacyBand = PrivacySafetyBand.HIGH),
            basis = if (name == null) SuggestedNameBasis.NONE else basis
        ),
        documentType = type,
        entities = DocumentEntities(),
        confidence = ConfidenceBreakdown(0.9f, 0.9f, 0.9f, 0f, 0f, 0f),
        modelSuggestedType = modelType,
        modelConfidence = if (modelType == null) 0f else 0.9f
    )

    private companion object {
        const val CreatedAt = 0L
    }
}
