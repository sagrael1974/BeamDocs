package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionMemoryRuleEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderEntity
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl.Companion.TARGET_KIND_DOCUMENT_TYPE
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl.Companion.TARGET_KIND_FOLDER
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl.Companion.TARGET_KIND_TITLE
import com.rafaelpaula.beamdocs.documents.domain.intelligence.CorrectionMemorySignalFingerprint
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.NO_TITLE_KEY
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class CorrectionMemoryRepositoryImplTest {

    private lateinit var dao: DocumentCorrectionPreferenceDao
    private lateinit var folderDao: FolderDao
    private lateinit var repository: CorrectionMemoryRepositoryImpl

    @Before
    fun setup() {
        dao = mock()
        folderDao = mock()
        repository = CorrectionMemoryRepositoryImpl(dao, folderDao, clock = SystemDefaultZoneClock)
        runBlocking {
            whenever(dao.getRulesForBucket(any(), any())).thenReturn(emptyList())
            whenever(dao.getRulesForAnalysis(any(), any(), any(), any())).thenReturn(emptyList())
            whenever(dao.getPreferencesForAnalysis(any(), any(), any())).thenReturn(emptyList())
        }
    }

    @Test
    fun `recordFolderCorrection increments normalized preference for valid correction`() = runTest {
        repository.recordFolderCorrection(
            analysisType = "bank",
            issuer = "BNP Paribas Bank Polska S.A.",
            folderId = 42L,
            confidence = 0.8f
        )

        verify(dao).incrementPreference(
            analysisType = eq("BANK"),
            issuerKey = eq("BNP PARIBAS"),
            titleKey = eq(NO_TITLE_KEY),
            folderId = eq(42L),
            now = any()
        )
        verify(dao).incrementRule(
            ruleId = eq("BANK|BNP PARIBAS|__NONE__|FOLDER|42"),
            analysisType = eq("BANK"),
            issuerKey = eq("BNP PARIBAS"),
            titleKey = eq(NO_TITLE_KEY),
            targetKind = eq(TARGET_KIND_FOLDER),
            targetKey = eq("42"),
            now = any()
        )
    }

    @Test
    fun `recordFolderCorrection relies on dao upsert for repeated corrections`() = runTest {
        repeat(2) {
            repository.recordFolderCorrection(
                analysisType = "medical",
                issuer = "Panda Med sp. z o.o.",
                folderId = 7L,
                confidence = 0.9f
            )
        }

        verify(dao, times(2)).incrementPreference(
            analysisType = eq("MEDICAL"),
            issuerKey = eq("PANDA MED"),
            titleKey = eq(NO_TITLE_KEY),
            folderId = eq(7L),
            now = any()
        )
    }

    @Test
    fun `accepting a stand-alone title records no title or folder learning`() = runTest {
        // A stand-alone title has no type, issuer or confidence (slice 4d).
        repository.recordTitleCorrection(null, null, "Świadectwo pracy", null)
        repository.recordFolderCorrection(null, null, 1L, null)

        verify(dao, never()).incrementPreference(any(), any(), any(), any(), any())
        verify(dao, never()).incrementRule(
            ruleId = any(),
            analysisType = any(),
            issuerKey = any(),
            titleKey = any(),
            targetKind = any(),
            targetKey = any(),
            now = any()
        )
    }

    @Test
    fun `recordFolderCorrection skips low confidence unknown type missing folder and missing issuer`() = runTest {
        repository.recordFolderCorrection("invoice", "ACME", 1L, 0.39f)
        repository.recordFolderCorrection("other", "ACME", 1L, 0.9f)
        repository.recordFolderCorrection("invoice", "ACME", null, 0.9f)
        repository.recordFolderCorrection("invoice", null, 1L, 0.9f)

        verify(dao, never()).incrementPreference(any(), any(), any(), any(), any())
    }

    @Test
    fun `accepting a title with type and issuer records no folder learning`() = runTest {
        repository.recordTitleCorrection("invoice", "ACME", "Rozliczenie energii", 0.9f)

        verify(dao, never()).incrementPreference(any(), any(), any(), any(), any())
        verify(dao, never()).incrementRule(
            ruleId = any(),
            analysisType = any(),
            issuerKey = any(),
            titleKey = any(),
            targetKind = eq(TARGET_KIND_FOLDER),
            targetKey = any(),
            now = any()
        )
    }

    @Test
    fun `getPreferredFolderForAnalysis requires at least two matching corrections`() = runTest {
        whenever(dao.getPreferencesForAnalysis("BANK", "BNP PARIBAS", NO_TITLE_KEY))
            .thenReturn(listOf(preference(folderId = 12L, count = 1, lastUsedAt = 200L)))
        whenever(folderDao.findFolderById(12L))
            .thenReturn(FolderEntity(id = 12L, name = "Bank", createdAt = 100L))

        val result = repository.getPreferredFolderForAnalysis(
            analysisType = "bank",
            issuer = "BNP Paribas",
            confidence = 0.8f
        )

        assertNull(result)
    }

    @Test
    fun `getPreferredFolderForAnalysis returns ranked dao preference when folder still exists`() = runTest {
        whenever(dao.getPreferencesForAnalysis("MEDICAL", "PANDA MED", NO_TITLE_KEY))
            .thenReturn(
                listOf(
                    preference(folderId = 11L, count = 2, lastUsedAt = 300L),
                    preference(folderId = 12L, count = 4, lastUsedAt = 200L)
                )
            )
        whenever(folderDao.findFolderById(11L))
            .thenReturn(FolderEntity(id = 11L, name = "Other", createdAt = 100L))
        whenever(folderDao.findFolderById(12L))
            .thenReturn(FolderEntity(id = 12L, name = "Medical", createdAt = 100L))

        val result = repository.getPreferredFolderForAnalysis(
            analysisType = "medical",
            issuer = "Panda Med",
            confidence = 0.8f
        )

        assertEquals(12L, result?.folder?.id)
        assertEquals("Medical", result?.folder?.name)
        assertNull(result?.sourceRuleId)
    }

    @Test
    fun `getPreferredFolderForAnalysis ignores stale preference when folder was deleted`() = runTest {
        whenever(dao.getPreferencesForAnalysis("INVOICE", "ACME", NO_TITLE_KEY))
            .thenReturn(
                listOf(
                    preference(folderId = 99L, count = 3, lastUsedAt = 300L),
                    preference(folderId = 12L, count = 2, lastUsedAt = 200L)
                )
            )
        whenever(folderDao.findFolderById(99L)).thenReturn(null)
        whenever(folderDao.findFolderById(12L))
            .thenReturn(FolderEntity(id = 12L, name = "Invoices", createdAt = 100L))

        val result = repository.getPreferredFolderForAnalysis(
            analysisType = "invoice",
            issuer = "ACME",
            confidence = 0.8f
        )

        assertEquals(12L, result?.folder?.id)
    }

    @Test
    fun `getPreferredFolderForAnalysis returns clear V2 winner before V4 counters`() = runTest {
        whenever(dao.getRulesForAnalysis("BANK", "BNP PARIBAS", NO_TITLE_KEY, TARGET_KIND_FOLDER))
            .thenReturn(
                listOf(
                    rule(targetKey = "12", positiveCount = 4, negativeCount = 0, lastUsedAt = 200L),
                    rule(targetKey = "13", positiveCount = 2, negativeCount = 0, lastUsedAt = 300L)
                )
            )
        whenever(dao.getPreferencesForAnalysis("BANK", "BNP PARIBAS", NO_TITLE_KEY))
            .thenReturn(listOf(preference(folderId = 13L, count = 9, lastUsedAt = 400L)))
        whenever(folderDao.findFolderById(12L))
            .thenReturn(FolderEntity(id = 12L, name = "Bank", createdAt = 100L))
        whenever(folderDao.findFolderById(13L))
            .thenReturn(FolderEntity(id = 13L, name = "Other", createdAt = 100L))

        val result = repository.getPreferredFolderForAnalysis(
            analysisType = "bank",
            issuer = "BNP Paribas",
            confidence = 0.9f
        )

        assertEquals(12L, result?.folder?.id)
        assertEquals("BANK|ISSUER|__NONE__|FOLDER|12", result?.sourceRuleId)
    }

    @Test
    fun `getPreferredFolderForAnalysis names no folder when V2 conflict is too close`() = runTest {
        whenever(dao.getRulesForAnalysis("BANK", "BNP PARIBAS", NO_TITLE_KEY, TARGET_KIND_FOLDER))
            .thenReturn(
                listOf(
                    rule(targetKey = "12", positiveCount = 3, negativeCount = 0, lastUsedAt = 200L),
                    rule(targetKey = "13", positiveCount = 3, negativeCount = 0, lastUsedAt = 300L)
                )
            )
        whenever(dao.getPreferencesForAnalysis("BANK", "BNP PARIBAS", NO_TITLE_KEY))
            .thenReturn(listOf(preference(folderId = 14L, count = 2, lastUsedAt = 400L)))
        listOf(12L, 13L, 14L).forEach { id ->
            whenever(folderDao.findFolderById(id))
                .thenReturn(FolderEntity(id = id, name = "Folder $id", createdAt = 100L))
        }

        val result = repository.getPreferredFolderForAnalysis("bank", "BNP Paribas", 0.9f)

        assertNull(result)
    }

    @Test
    fun `getPreferredFolderForAnalysis ignores V2 rule when negative count catches positive count`() = runTest {
        whenever(dao.getRulesForAnalysis("BANK", "BNP PARIBAS", NO_TITLE_KEY, TARGET_KIND_FOLDER))
            .thenReturn(listOf(rule(targetKey = "12", positiveCount = 3, negativeCount = 3)))
        whenever(dao.getPreferencesForAnalysis("BANK", "BNP PARIBAS", NO_TITLE_KEY))
            .thenReturn(listOf(preference(folderId = 12L, count = 3, lastUsedAt = 400L)))
        whenever(folderDao.findFolderById(12L))
            .thenReturn(FolderEntity(id = 12L, name = "Bank", createdAt = 100L))

        val result = repository.getPreferredFolderForAnalysis("bank", "BNP Paribas", 0.9f)

        assertNull(result)
    }

    @Test
    fun `getPreferredFolderForAnalysis keeps one issuer's document types apart`() = runTest {
        whenever(dao.getRulesForAnalysis("INVOICE", "ACME", NO_TITLE_KEY, TARGET_KIND_FOLDER))
            .thenReturn(listOf(rule(targetKey = "12", positiveCount = 3, negativeCount = 0)))
        whenever(dao.getRulesForAnalysis("CONTRACT", "ACME", NO_TITLE_KEY, TARGET_KIND_FOLDER))
            .thenReturn(listOf(rule(targetKey = "13", positiveCount = 3, negativeCount = 0)))
        whenever(folderDao.findFolderById(12L))
            .thenReturn(FolderEntity(id = 12L, name = "Invoices", createdAt = 100L))
        whenever(folderDao.findFolderById(13L))
            .thenReturn(FolderEntity(id = 13L, name = "Contracts", createdAt = 100L))

        assertEquals(12L, repository.getPreferredFolderForAnalysis("invoice", "ACME", 0.9f)?.folder?.id)
        assertEquals(13L, repository.getPreferredFolderForAnalysis("contract", "ACME", 0.9f)?.folder?.id)
        assertNull(repository.getPreferredFolderForAnalysis("receipt", "ACME", 0.9f))
    }

    @Test
    fun `recordTitleCorrection stores shadow title pattern only for changed safe title`() = runTest {
        repository.recordTitleCorrection(
            analysisType = "invoice",
            issuer = "ACME Corp",
            title = "Invoice ACME 2026-05-10 123,45 EUR",
            confidence = 0.8f
        )

        verify(dao).incrementRule(
            ruleId = eq("INVOICE|ACME CORP|__NONE__|TITLE|ACME"),
            analysisType = eq("INVOICE"),
            issuerKey = eq("ACME CORP"),
            titleKey = eq(NO_TITLE_KEY),
            targetKind = eq(TARGET_KIND_TITLE),
            targetKey = eq("ACME"),
            now = any()
        )
    }

    @Test
    fun `recordTitleCorrection stores document title with institution token`() = runTest {
        repository.recordTitleCorrection(
            analysisType = "invoice",
            issuer = "0 PAIR Finance",
            title = "Mandat ZTM",
            confidence = 0.63f
        )

        verify(dao).incrementRule(
            ruleId = eq("INVOICE|0 PAIR FINANCE|__NONE__|TITLE|MANDAT ZTM"),
            analysisType = eq("INVOICE"),
            issuerKey = eq("0 PAIR FINANCE"),
            titleKey = eq(NO_TITLE_KEY),
            targetKind = eq(TARGET_KIND_TITLE),
            targetKey = eq("MANDAT ZTM"),
            now = any()
        )
    }

    @Test
    fun `recordTitleCorrection repeats into the same document title rule`() = runTest {
        repeat(6) {
            repository.recordTitleCorrection(
                analysisType = "invoice",
                issuer = "0 PAIR Finance",
                title = "Mandat ZTM",
                confidence = 0.63f
            )
        }

        verify(dao, times(6)).incrementRule(
            ruleId = eq("INVOICE|0 PAIR FINANCE|__NONE__|TITLE|MANDAT ZTM"),
            analysisType = eq("INVOICE"),
            issuerKey = eq("0 PAIR FINANCE"),
            titleKey = eq(NO_TITLE_KEY),
            targetKind = eq(TARGET_KIND_TITLE),
            targetKey = eq("MANDAT ZTM"),
            now = any()
        )
    }

    @Test
    fun `recordTitleCorrection stores versioned date pattern for short generic title`() = runTest {
        repository.recordTitleCorrection(
            analysisType = "official_letter",
            issuer = "ACME Corp",
            title = "  mąndat  ",
            confidence = 0.8f
        )

        verify(dao).incrementRule(
            ruleId = eq("OFFICIAL_LETTER|ACME CORP|__NONE__|TITLE|TITLE_PATTERN_V1 MANDAT DATE"),
            analysisType = eq("OFFICIAL_LETTER"),
            issuerKey = eq("ACME CORP"),
            titleKey = eq(NO_TITLE_KEY),
            targetKind = eq(TARGET_KIND_TITLE),
            targetKey = eq("TITLE_PATTERN_V1|MANDAT|DATE"),
            now = any()
        )
    }

    @Test
    fun `recordTitleCorrection does not add date token for complete manual titles`() = runTest {
        repository.recordTitleCorrection("invoice", "ACME Corp", "Faktura IKEA 2026-06", 0.8f)
        repository.recordTitleCorrection("invoice", "ACME Corp", "Faktura 12345", 0.8f)
        repository.recordTitleCorrection("insurance", "AOK", "AOK Schreiben 12.05.2026", 0.8f)
        repository.recordTitleCorrection("contract", "ACME Corp", "Umowa Jan", 0.8f)

        verify(dao, never()).incrementRule(
            ruleId = any(),
            analysisType = any(),
            issuerKey = any(),
            titleKey = any(),
            targetKind = eq(TARGET_KIND_TITLE),
            targetKey = eq("TITLE_PATTERN_V1|FAKTURA|DATE"),
            now = any()
        )
        verify(dao, never()).incrementRule(
            ruleId = any(),
            analysisType = any(),
            issuerKey = any(),
            titleKey = any(),
            targetKind = eq(TARGET_KIND_TITLE),
            targetKey = eq("TITLE_PATTERN_V1|UMOWA|DATE"),
            now = any()
        )
    }

    @Test
    fun `getTitleMemorySignal is shadow only and requires clear winner`() = runTest {
        whenever(dao.getRulesForAnalysis("INVOICE", "ACME CORP", NO_TITLE_KEY, TARGET_KIND_TITLE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "ACME",
                        positiveCount = 3,
                        negativeCount = 0,
                        lastUsedAt = 300L
                    ),
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "OTHER",
                        positiveCount = 1,
                        negativeCount = 0,
                        lastUsedAt = 200L
                    )
                )
            )

        val result = repository.getTitleMemorySignal(
            analysisType = "invoice",
            issuer = "ACME Corp",
            title = "Invoice ACME",
            confidence = 0.8f,
            analysisDate = null,
            createdAtMillis = null
        )

        assertEquals("ACME", result?.normalizedTitleKey)
        assertEquals("Acme", result?.suggestedTitle)
        assertEquals(75, result?.score)
        assertEquals(50, result?.scoreGap)
    }

    @Test
    fun `getTitleMemorySignal returns learned title even when current suggestion is generic scan name`() = runTest {
        whenever(dao.getRulesForAnalysis("INVOICE", "ACME CORP", NO_TITLE_KEY, TARGET_KIND_TITLE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "TITLE_PATTERN_V1|MANDAT|DATE",
                        positiveCount = 3,
                        negativeCount = 0,
                        lastUsedAt = 300L
                    )
                )
            )

        val result = repository.getTitleMemorySignal(
            analysisType = "invoice",
            issuer = "ACME Corp",
            title = "Scan 2026 06 01",
            confidence = 0.8f,
            analysisDate = "2026-06-01",
            createdAtMillis = 0L
        )

        assertEquals("TITLE_PATTERN_V1|MANDAT|DATE", result?.normalizedTitleKey)
        assertEquals("Mandat 2026-06-01", result?.suggestedTitle)
        assertEquals(75, result?.score)
    }

    @Test
    fun `getTitleMemorySignal uses document period for month year title pattern`() = runTest {
        whenever(dao.getRulesForAnalysis("BANK", "SPARKASSE", NO_TITLE_KEY, TARGET_KIND_TITLE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "TITLE_PATTERN_V1|KONTOAUSZUG|MONTH_YEAR",
                        positiveCount = 3,
                        negativeCount = 0,
                        lastUsedAt = 300L
                    )
                )
            )

        val result = repository.getTitleMemorySignal(
            analysisType = "bank",
            issuer = "Sparkasse",
            title = "Scan 2026 06 01",
            confidence = 0.8f,
            analysisDate = "2026-05",
            createdAtMillis = 1_780_000_000_000L
        )

        assertEquals("Kontoauszug 2026-05", result?.suggestedTitle)
    }

    @Test
    fun `getTitleMemorySignal returns repeated document title with institution token`() = runTest {
        whenever(dao.getRulesForAnalysis("INVOICE", "0 PAIR FINANCE", NO_TITLE_KEY, TARGET_KIND_TITLE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "MANDAT ZTM",
                        positiveCount = 6,
                        negativeCount = 0,
                        lastUsedAt = 300L
                    )
                )
            )

        val result = repository.getTitleMemorySignal(
            analysisType = "invoice",
            issuer = "0 PAIR Finance",
            title = "Scan 2026 06 01",
            confidence = 0.63f,
            analysisDate = null,
            createdAtMillis = null
        )

        assertEquals("MANDAT ZTM", result?.normalizedTitleKey)
        assertEquals("Mandat ZTM", result?.suggestedTitle)
        assertEquals(6, result?.positiveCount)
        assertEquals(150, result?.score)
    }

    @Test
    fun `getTitleMemorySignal keeps dominant learned title after one alternate manual title`() = runTest {
        whenever(dao.getRulesForAnalysis("INVOICE", "0 PAIR FINANCE", NO_TITLE_KEY, TARGET_KIND_TITLE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "TITLE_PATTERN_V1|MANDAT|DATE",
                        positiveCount = 5,
                        negativeCount = 0,
                        lastUsedAt = 200L
                    ),
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "MANDACIK",
                        positiveCount = 1,
                        negativeCount = 0,
                        lastUsedAt = 400L
                    )
                )
            )

        val result = repository.getTitleMemorySignal(
            analysisType = "invoice",
            issuer = "0 PAIR Finance",
            title = "Scan 2026 06 01",
            confidence = 0.63f,
            analysisDate = "2026-06-01",
            createdAtMillis = null
        )

        assertEquals("TITLE_PATTERN_V1|MANDAT|DATE", result?.normalizedTitleKey)
        assertEquals(5, result?.positiveCount)
        assertEquals(125, result?.score)
        assertEquals(100, result?.scoreGap)
    }

    @Test
    fun `getTitleMemorySignal suppresses title when alternate title is not clearly weaker`() = runTest {
        whenever(dao.getRulesForAnalysis("INVOICE", "0 PAIR FINANCE", NO_TITLE_KEY, TARGET_KIND_TITLE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "TITLE_PATTERN_V1|MANDAT|DATE",
                        positiveCount = 3,
                        negativeCount = 0,
                        lastUsedAt = 200L
                    ),
                    rule(
                        targetKind = TARGET_KIND_TITLE,
                        targetKey = "MANDACIK",
                        positiveCount = 3,
                        negativeCount = 0,
                        lastUsedAt = 400L
                    )
                )
            )

        val result = repository.getTitleMemorySignal(
            analysisType = "invoice",
            issuer = "0 PAIR Finance",
            title = "Scan 2026 06 01",
            confidence = 0.63f,
            analysisDate = "2026-06-01",
            createdAtMillis = null
        )

        assertNull(result)
    }

    @Test
    fun `demoteRule increments negative count for source rule`() = runTest {
        repository.demoteRule("rule-1", "folder_corrected")

        verify(dao).incrementRuleNegative(eq("rule-1"), any())
    }

    @Test
    fun `recordDocumentTypeCorrection stores safe fingerprint as local signal bucket`() = runTest {
        val fingerprint = CorrectionMemorySignalFingerprint(
            "TYPE=INVOICE|EVIDENCE=KEYWORD:2|ENTITY=AMOUNT|STRUCTURE=NONE|PACK=1|CONFLICT=NONE"
        )

        repository.recordDocumentTypeCorrection(
            analysisType = "invoice",
            issuer = "ACME",
            signalFingerprint = fingerprint,
            correctedType = DocumentType.INVOICE,
            confidence = 0.8f
        )

        verify(dao).deleteRulesForAnalysisExceptTarget(
            analysisType = eq("INVOICE"),
            issuerKey = eq("ACME"),
            titleKey = eq(fingerprint.value),
            targetKind = eq(TARGET_KIND_DOCUMENT_TYPE),
            targetKey = eq("INVOICE")
        )
        verify(dao).incrementRule(
            ruleId = eq("INVOICE|ACME|${fingerprint.value.replace("|", " ")}|DOCUMENT_TYPE|INVOICE"),
            analysisType = eq("INVOICE"),
            issuerKey = eq("ACME"),
            titleKey = eq(fingerprint.value),
            targetKind = eq(TARGET_KIND_DOCUMENT_TYPE),
            targetKey = eq("INVOICE"),
            now = any()
        )
    }

    @Test
    fun `getDocumentTypeBoost requires repeated matching corrections`() = runTest {
        val fingerprint = CorrectionMemorySignalFingerprint("TYPE=INVOICE|EVIDENCE=KEYWORD:2|PACK=1")
        whenever(dao.getRulesForAnalysis("INVOICE", "ACME", fingerprint.value, TARGET_KIND_DOCUMENT_TYPE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_DOCUMENT_TYPE,
                        targetKey = "INVOICE",
                        titleKey = fingerprint.value,
                        positiveCount = 1,
                        negativeCount = 0
                    )
                )
            )

        val result = repository.getDocumentTypeBoost(
            analysisType = "invoice",
            issuer = "ACME",
            signalFingerprint = fingerprint,
            candidateType = DocumentType.INVOICE,
            confidence = 0.8f
        )

        assertNull(result)
    }

    @Test
    fun `getDocumentTypeBoost returns clear matching newest winner`() = runTest {
        val fingerprint = CorrectionMemorySignalFingerprint("TYPE=INVOICE|EVIDENCE=KEYWORD:2|PACK=1")
        whenever(dao.getRulesForAnalysis("INVOICE", "ACME", fingerprint.value, TARGET_KIND_DOCUMENT_TYPE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_DOCUMENT_TYPE,
                        targetKey = "INVOICE",
                        titleKey = fingerprint.value,
                        positiveCount = 3,
                        negativeCount = 0,
                        lastUsedAt = 300L
                    ),
                    rule(
                        targetKind = TARGET_KIND_DOCUMENT_TYPE,
                        targetKey = "RECEIPT",
                        titleKey = fingerprint.value,
                        positiveCount = 1,
                        negativeCount = 0,
                        lastUsedAt = 200L
                    )
                )
            )

        val result = repository.getDocumentTypeBoost(
            analysisType = "invoice",
            issuer = "ACME",
            signalFingerprint = fingerprint,
            candidateType = DocumentType.INVOICE,
            confidence = 0.8f
        )

        assertEquals(DocumentType.INVOICE, result?.targetType)
        assertEquals(fingerprint, result?.signalFingerprint)
        assertEquals(3, result?.positiveCount)
        assertEquals(75, result?.score)
        assertEquals(75, result?.scoreGap)
    }

    @Test
    fun `getDocumentTypeBoost stops favoring older type after newer conflicting correction`() = runTest {
        val fingerprint = CorrectionMemorySignalFingerprint("TYPE=INVOICE|EVIDENCE=KEYWORD:2|PACK=1")
        whenever(dao.getRulesForAnalysis("INVOICE", "ACME", fingerprint.value, TARGET_KIND_DOCUMENT_TYPE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_DOCUMENT_TYPE,
                        targetKey = "INVOICE",
                        titleKey = fingerprint.value,
                        positiveCount = 2,
                        negativeCount = 0,
                        lastUsedAt = 100L
                    ),
                    rule(
                        targetKind = TARGET_KIND_DOCUMENT_TYPE,
                        targetKey = "RECEIPT",
                        titleKey = fingerprint.value,
                        positiveCount = 1,
                        negativeCount = 0,
                        lastUsedAt = 300L
                    )
                )
            )

        val result = repository.getDocumentTypeBoost(
            analysisType = "invoice",
            issuer = "ACME",
            signalFingerprint = fingerprint,
            candidateType = DocumentType.INVOICE,
            confidence = 0.8f
        )

        assertNull(result)
    }

    @Test
    fun `getDocumentTypeBoost prefers fresh repeated type over older corrections`() = runTest {
        val fingerprint = CorrectionMemorySignalFingerprint("TYPE=RECEIPT|EVIDENCE=KEYWORD:2|PACK=1")
        whenever(dao.getRulesForAnalysis("RECEIPT", "ACME", fingerprint.value, TARGET_KIND_DOCUMENT_TYPE))
            .thenReturn(
                listOf(
                    rule(
                        targetKind = TARGET_KIND_DOCUMENT_TYPE,
                        targetKey = "INVOICE",
                        titleKey = fingerprint.value,
                        positiveCount = 2,
                        negativeCount = 0,
                        lastUsedAt = 100L
                    ),
                    rule(
                        targetKind = TARGET_KIND_DOCUMENT_TYPE,
                        targetKey = "RECEIPT",
                        titleKey = fingerprint.value,
                        positiveCount = 3,
                        negativeCount = 0,
                        lastUsedAt = 500L
                    )
                )
            )

        val result = repository.getDocumentTypeBoost(
            analysisType = "receipt",
            issuer = "ACME",
            signalFingerprint = fingerprint,
            candidateType = DocumentType.RECEIPT,
            confidence = 0.8f
        )

        assertEquals(DocumentType.RECEIPT, result?.targetType)
        assertEquals(3, result?.positiveCount)
        assertEquals(75, result?.score)
        assertEquals(75, result?.scoreGap)
    }

    @Test
    fun `forgetCorrectionsForIssuer deletes only normalized issuer buckets`() = runTest {
        repository.forgetCorrectionsForIssuer("ACME sp. z o.o.")

        verify(dao).deleteRulesForIssuer("ACME")
        verify(dao).deletePreferencesForIssuer("ACME")
    }

    @Test
    fun `hasCorrectionsForIssuer checks rules and legacy preferences for normalized issuer`() = runTest {
        whenever(dao.countRulesForIssuer("ACME")).thenReturn(0)
        whenever(dao.countPreferencesForIssuer("ACME")).thenReturn(1)

        val result = repository.hasCorrectionsForIssuer("ACME sp. z o.o.")

        assertEquals(true, result)
        verify(dao).countRulesForIssuer("ACME")
        verify(dao).countPreferencesForIssuer("ACME")
    }

    @Test
    fun `getPreferredFolderForAnalysis skips unsupported analysis keys`() = runTest {
        assertNull(repository.getPreferredFolderForAnalysis("other", "ACME", 0.9f))
        assertNull(repository.getPreferredFolderForAnalysis("invoice", "ACME", 0.39f))
        assertNull(repository.getPreferredFolderForAnalysis("invoice", null, 0.9f))

        verifyNoInteractions(dao, folderDao)
    }

    private fun preference(
        folderId: Long,
        count: Int,
        lastUsedAt: Long
    ): DocumentCorrectionPreferenceEntity =
        DocumentCorrectionPreferenceEntity(
            id = 1L,
            analysisType = "TYPE",
            normalizedIssuerKey = "ISSUER",
            normalizedTitleKey = NO_TITLE_KEY,
            folderId = folderId,
            count = count,
            createdAt = 100L,
            lastUsedAt = lastUsedAt
        )

    private fun rule(
        targetKind: String = TARGET_KIND_FOLDER,
        targetKey: String,
        titleKey: String = NO_TITLE_KEY,
        positiveCount: Int,
        negativeCount: Int,
        lastUsedAt: Long = 100L
    ): DocumentCorrectionMemoryRuleEntity =
        DocumentCorrectionMemoryRuleEntity(
            ruleId = "BANK|ISSUER|$titleKey|$targetKind|$targetKey",
            analysisType = "BANK",
            normalizedIssuerKey = "ISSUER",
            normalizedTitleKey = titleKey,
            targetKind = targetKind,
            targetKey = targetKey,
            positiveCount = positiveCount,
            negativeCount = negativeCount,
            createdAt = 100L,
            lastUsedAt = lastUsedAt
        )
}
