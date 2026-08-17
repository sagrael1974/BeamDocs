package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ArtifactMaterializerTest {

    private val ref = DocumentPdfRef(ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d"))
    private val key = "dpdf-${ref.id.value}"
    private val source = "/legacy/document.bdpdf"

    @Test
    fun `copy then atomic commit then legacy delete materializes artifact`() = runTest {
        val records = FakeRecords(candidate(source))
        val store: SecureDocumentStore = mock()
        whenever(store.copyArtifactToStorageKey(source, key, ref.kind)).thenReturn(SecureArtifactCopyResult.Created)

        val result = materializer(records, store, testScheduler).materializeBatch()

        assertEquals(1, result.materialized)
        assertEquals(listOf(ArtifactCommitState.REGISTERED), records.commits)
        verify(store).deleteArtifact(source)
    }

    @Test
    fun `restart after copy checkpoint commits already present target`() = runTest {
        val records = FakeRecords(candidate(source))
        val store: SecureDocumentStore = mock()
        whenever(store.copyArtifactToStorageKey(source, key, ref.kind)).thenReturn(SecureArtifactCopyResult.SourceMissing)
        whenever(store.artifactPath(key, ref.kind)).thenReturn("/new/document.bdpdf")
        whenever(store.exists("/new/document.bdpdf")).thenReturn(true)

        val result = materializer(records, store, testScheduler).materializeBatch()

        assertEquals(1, result.materialized)
        assertEquals(listOf(ArtifactCommitState.REGISTERED), records.commits)
    }

    @Test
    fun `missing source becomes missing without deleting or changing document outside transaction`() = runTest {
        val records = FakeRecords(candidate(source))
        val store: SecureDocumentStore = mock()
        whenever(store.copyArtifactToStorageKey(source, key, ref.kind)).thenReturn(SecureArtifactCopyResult.SourceMissing)
        whenever(store.artifactPath(key, ref.kind)).thenReturn("/new/document.bdpdf")
        whenever(store.exists("/new/document.bdpdf")).thenReturn(false)

        val result = materializer(records, store, testScheduler).materializeBatch()

        assertEquals(1, result.missing)
        assertEquals(listOf(ArtifactCommitState.MISSING), records.commits)
        verify(store, never()).deleteArtifact(any())
    }

    @Test
    fun `commit race does not delete the legacy source`() = runTest {
        val records = FakeRecords(candidate(source), commitResult = ArtifactCommitResult.LOST_RACE)
        val store: SecureDocumentStore = mock()
        whenever(store.copyArtifactToStorageKey(source, key, ref.kind)).thenReturn(SecureArtifactCopyResult.AlreadyPresent)

        val result = materializer(records, store, testScheduler).materializeBatch()

        assertEquals(0, result.materialized)
        verify(store, never()).deleteArtifact(any())
    }

    @Test
    fun `interruption after commit leaves materialized ref reachable and keeps only an orphan source`() = runTest {
        val records = FakeRecords(candidate(source))
        val store: SecureDocumentStore = mock()
        whenever(store.copyArtifactToStorageKey(source, key, ref.kind)).thenReturn(SecureArtifactCopyResult.Created)
        doThrow(IllegalStateException()).whenever(store).deleteArtifact(source)

        val result = materializer(records, store, testScheduler).materializeBatch()

        assertEquals(1, result.materialized)
        assertEquals(listOf(ArtifactCommitState.REGISTERED), records.commits)
    }

    private fun materializer(
        records: FakeRecords,
        store: SecureDocumentStore,
        scheduler: TestCoroutineScheduler
    ): ArtifactMaterializer {
        val dispatcher = StandardTestDispatcher(scheduler)
        return ArtifactMaterializer(
            records = records,
            documentStore = store,
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        )
    }

    private fun candidate(sourcePath: String?) = PendingArtifact(
        ref = ref,
        storageKey = key,
        sourcePath = sourcePath,
        owner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, 7L)
    )

    private class FakeRecords(
        private val candidate: PendingArtifact,
        private val commitResult: ArtifactCommitResult = ArtifactCommitResult.APPLIED
    ) : ArtifactMaterializationStore {
        val commits = mutableListOf<ArtifactCommitState>()

        override suspend fun pending(limit: Int): List<PendingArtifact> = listOf(candidate)

        override suspend fun commit(
            candidate: PendingArtifact,
            target: ArtifactCommitState
        ): ArtifactCommitResult {
            commits += target
            return commitResult
        }

        override suspend fun processablePendingCount(): Int = 0

        override suspend fun stagingPendingCount(): Int = 2
    }
}
