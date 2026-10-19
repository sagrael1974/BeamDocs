package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.file.AndroidLegacyDeletionStorageLayout
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The two ways `commit` can fail, told apart.
 *
 * `ArtifactMaterializerTest` pins what the batch does with a store that throws, but it drives a
 * fake store — so it cannot see whether this adapter turns a cancellation into `FAILED` on its way
 * out. Both cases below therefore go through a real Room transaction and differ only in what the
 * DAO throws inside it.
 */
@RunWith(AndroidJUnit4::class)
class RoomArtifactMaterializationStoreCancellationTest {

    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun cancellationInsideTheTransactionPropagatesInsteadOfBecomingAFailedCommit() = runBlocking {
        val store = storeThrowing(CancellationException("scope cancelled"))

        val thrown = runCatching {
            store.commit(candidate(), ArtifactCommitState.REGISTERED)
        }.exceptionOrNull()

        assertTrue(
            "a dying scope must not be reported as a candidate the batch can retry",
            thrown is CancellationException
        )
    }

    @Test
    fun anOrdinaryFailureInsideTheTransactionStillMapsToFailed() = runBlocking {
        val store = storeThrowing(IllegalStateException("database unavailable"))

        assertEquals(
            ArtifactCommitResult.FAILED,
            store.commit(candidate(), ArtifactCommitState.REGISTERED)
        )
    }

    private fun storeThrowing(failure: Throwable) = RoomArtifactMaterializationStore(
        database = database,
        registryDao = ThrowingArtifactRegistryDao(failure),
        escrowDao = database.artifactEscrowDao(),
        documentsDao = database.documentsDao(),
        ownerReferences = database.artifactOwnerReferenceDao(),
        targetPolicy = LegacyDeletionTargetPolicy(
            AndroidLegacyDeletionStorageLayout(InstrumentationRegistry.getInstrumentation().targetContext)
        )
    )

    private fun candidate() = PendingArtifact(
        ref = REF,
        storageKey = "dpdf-${REF.id.value}",
        sourcePath = "/legacy/document.bdpdf",
        owner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, 7L)
    )

    /**
     * Fails on the first statement the transaction runs, so the test needs no seeded rows and the
     * only thing under test is how the failure leaves the adapter.
     */
    private class ThrowingArtifactRegistryDao(private val failure: Throwable) : ArtifactRegistryDao {
        override suspend fun markMaterialized(
            artifactId: String,
            fromState: String,
            toState: String,
            storageKey: String,
            updatedAt: Long
        ): Int = throw failure

        override suspend fun insert(entity: ArtifactRegistryEntity) = throw failure
        override suspend fun getById(artifactId: String): ArtifactRegistryEntity? = throw failure
        override suspend fun getByOwner(ownerType: String, ownerId: String): ArtifactRegistryEntity? =
            throw failure

        override suspend fun inState(
            state: String,
            kind: String?,
            limit: Int
        ): List<ArtifactRegistryEntity> = throw failure

        override suspend fun processablePending(limit: Int): List<ArtifactRegistryEntity> = throw failure
        override suspend fun processablePendingCount(): Int = throw failure
        override suspend fun stagingPendingCount(): Int = throw failure
        override suspend fun existsInState(state: String): Boolean = throw failure
        override suspend fun updateState(
            artifactId: String,
            fromState: String,
            toState: String,
            updatedAt: Long
        ): Int = throw failure

        override suspend fun pruneRetired(retiredStates: List<String>, olderThanMillis: Long): Int =
            throw failure
    }

    private companion object {
        val REF = DocumentPdfRef(ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d"))
    }
}
