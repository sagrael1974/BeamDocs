package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentCorrectionPreferenceEntity
import com.rafaelpaula.beamdocs.documents.data.local.FolderDao
import com.rafaelpaula.beamdocs.documents.data.local.FolderEntity
import com.rafaelpaula.beamdocs.documents.domain.intelligence.NO_TITLE_KEY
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
        repository = CorrectionMemoryRepositoryImpl(dao, folderDao)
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
    fun `recordFolderCorrection skips low confidence unknown type missing folder and missing issuer`() = runTest {
        repository.recordFolderCorrection("invoice", "ACME", 1L, 0.39f)
        repository.recordFolderCorrection("other", "ACME", 1L, 0.9f)
        repository.recordFolderCorrection("invoice", "ACME", null, 0.9f)
        repository.recordFolderCorrection("invoice", null, 1L, 0.9f)

        verify(dao, never()).incrementPreference(any(), any(), any(), any(), any())
    }

    @Test
    fun `getPreferredFolderForAnalysis requires at least two matching corrections`() = runTest {
        whenever(
            dao.getBestPreference(
                analysisType = "BANK",
                issuerKey = "BNP PARIBAS",
                titleKey = NO_TITLE_KEY,
                minCount = 2
            )
        ).thenReturn(null)

        val result = repository.getPreferredFolderForAnalysis(
            analysisType = "bank",
            issuer = "BNP Paribas",
            confidence = 0.8f
        )

        assertNull(result)
        verify(dao).getBestPreference(
            analysisType = "BANK",
            issuerKey = "BNP PARIBAS",
            titleKey = NO_TITLE_KEY,
            minCount = 2
        )
        verifyNoInteractions(folderDao)
    }

    @Test
    fun `getPreferredFolderForAnalysis returns ranked dao preference when folder still exists`() = runTest {
        whenever(dao.getBestPreference("MEDICAL", "PANDA MED", NO_TITLE_KEY, 2))
            .thenReturn(preference(folderId = 12L, count = 4, lastUsedAt = 200L))
        whenever(folderDao.findFolderById(12L))
            .thenReturn(FolderEntity(id = 12L, name = "Medical", createdAt = 100L))

        val result = repository.getPreferredFolderForAnalysis(
            analysisType = "medical",
            issuer = "Panda Med",
            confidence = 0.8f
        )

        assertEquals(12L, result?.id)
        assertEquals("Medical", result?.name)
        verify(dao).getBestPreference(
            analysisType = "MEDICAL",
            issuerKey = "PANDA MED",
            titleKey = NO_TITLE_KEY,
            minCount = 2
        )
    }

    @Test
    fun `getPreferredFolderForAnalysis ignores stale preference when folder was deleted`() = runTest {
        whenever(dao.getBestPreference("INVOICE", "ACME", NO_TITLE_KEY, 2))
            .thenReturn(preference(folderId = 99L, count = 3, lastUsedAt = 300L))
        whenever(folderDao.findFolderById(99L)).thenReturn(null)

        val result = repository.getPreferredFolderForAnalysis(
            analysisType = "invoice",
            issuer = "ACME",
            confidence = 0.8f
        )

        assertNull(result)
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
}
