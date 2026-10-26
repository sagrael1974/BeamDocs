package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactRetirementPlan
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionPublication
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The revision write only SQLite can prove: columns, journal and registry move together. */
class RoomDocumentRevisionRowsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    private val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
    private val store = pathOnlyStore()
    private val locators = LegacyArtifactLocatorResolver(registry)
    private val paths = DocumentArtifactPaths(
        locators,
        ArtifactReadPathResolver(locators, ArtifactStoragePathResolver(registry, store), noMaterialization)
    )
    private val rows = RoomDocumentRevisionRows(
        dao = database.documentsDao(),
        selector = DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators, registry), paths, store, dispatchers),
        artifacts = RoomDocumentDeletionSnapshotReader(
            database.documentsDao(), database.documentOcrArtifactDao(), locators, database.artifactRegistryDao()
        ),
        registry = registry,
        journalDao = database.artifactCommitJournalDao(),
        intentDao = database.legacyArtifactDeleteIntentDao()
    )

    private val source = DocumentPdfRef(id(1))
    private val current = registered(DocumentPdfRef(id(2)))
    private val payload = registered(DocumentTextArtifactRef(id(3)))
    private val signature = registered(DocumentThumbnailRef(id(4)))
    private val thumbnail = registered(DocumentThumbnailRef(id(5)))

    @After fun tearDown() = database.close()

    @Test fun publishingSwapsTheColumnsAndRetiresTheSupersededRevisionTogether() = runBlocking {
        insertRevision(requiresSignature = true)
        val row = requireNotNull(rows.read(DOCUMENT_ID))
        assertTrue(row.isValid)
        assertEquals(signature, row.signatureRef)
        val retired = listOfNotNull(row.currentPdf, row.payload, row.thumbnail)
        assertEquals(3, retired.size)
        val next = RevisionPublication(
            revision = 2,
            currentPdf = DocumentPdfRef(id(6)),
            payload = DocumentTextArtifactRef(id(7)),
            signature = signature,
            thumbnail = DocumentThumbnailRef(id(8)),
            clearsSignatureRequest = true
        )

        val published = database.withTransaction {
            rows.publishWithinTransaction(row, next, ArtifactRetirementPlan("retire-intent", retired, emptyList()))
        }

        assertTrue(published)
        val entity = requireNotNull(database.documentsDao().getById(DOCUMENT_ID))
        assertEquals(2L, entity.revisionNumber)
        assertEquals(ArtifactRefCodec.encode(source), entity.fileUri)
        assertEquals(ArtifactRefCodec.encode(next.currentPdf!!), entity.currentPdfRef)
        assertEquals(ArtifactRefCodec.encode(signature), entity.signatureSnapshotRef)
        assertEquals(ArtifactRefCodec.encode(next.thumbnail!!), entity.thumbnailUri)
        assertFalse(entity.requiresSignature)
        listOf(current, payload, thumbnail).forEach {
            assertEquals("DELETED", database.artifactRegistryDao().getById(it.id.value)?.state)
        }
        assertEquals("REGISTERED", database.artifactRegistryDao().getById(signature.id.value)?.state)
        assertEquals(3, database.artifactCommitJournalDao().openCount())
    }

    @Test fun aRowChangedSinceTheReadIsNeitherWrittenNorJournalled() = runBlocking {
        insertRevision(requiresSignature = false)
        val row = requireNotNull(rows.read(DOCUMENT_ID))
        database.openHelper.writableDatabase.execSQL("UPDATE documents SET revisionNumber = 2 WHERE id = $DOCUMENT_ID")
        val reset = RevisionPublication(2, null, null, null, null, clearsSignatureRequest = false)

        val published = database.withTransaction {
            rows.publishWithinTransaction(row, reset, ArtifactRetirementPlan("retire-intent", listOfNotNull(row.currentPdf), emptyList()))
        }

        assertFalse(published)
        assertEquals(ArtifactRefCodec.encode(current), database.documentsDao().getById(DOCUMENT_ID)?.currentPdfRef)
        assertEquals("REGISTERED", database.artifactRegistryDao().getById(current.id.value)?.state)
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    /**
     * The publication used to write the whole row it read in the same transaction. It now names its
     * six columns, so the contract to keep is exactly that: the row after it equals the row before
     * it with those six replaced, whatever else the row holds.
     */
    @Test fun publishingWritesTheRevisionColumnsAndNothingElse() = runBlocking {
        database.documentsDao().insert(
            baseEntity().copy(
                fileName = "Kept name.pdf",
                nameSource = DocumentNameSource.USER,
                folderId = 12L,
                isFavorite = true,
                extractedText = "kept text",
                ocrStatus = OcrStatus.DONE,
                category = "bank",
                suggestedName = "Kept suggestion",
                suggestedNameBasis = "ISSUER",
                analysisType = "BANK",
                analysisConfidence = 0.5f,
                namingSuppressedFieldCount = 2,
                fileSizeBytes = 2048L,
                pageCount = 3,
                sourceThumbnailRef = "kept-source-thumbnail",
                requiresSignature = true,
                thumbnailUri = ArtifactRefCodec.encode(thumbnail),
                revisionNumber = 1,
                currentPdfRef = ArtifactRefCodec.encode(current),
                editingPayloadRef = ArtifactRefCodec.encode(payload),
                signatureSnapshotRef = ArtifactRefCodec.encode(signature)
            )
        )
        val before = requireNotNull(database.documentsDao().getById(DOCUMENT_ID))
        val row = requireNotNull(rows.read(DOCUMENT_ID))
        val next = RevisionPublication(
            revision = 2,
            currentPdf = DocumentPdfRef(id(6)),
            payload = DocumentTextArtifactRef(id(7)),
            signature = null,
            thumbnail = DocumentThumbnailRef(id(8)),
            clearsSignatureRequest = true
        )

        val published = database.withTransaction {
            rows.publishWithinTransaction(row, next, ArtifactRetirementPlan("retire-intent", emptyList(), emptyList()))
        }

        assertTrue(published)
        assertEquals(
            before.copy(
                revisionNumber = 2,
                currentPdfRef = ArtifactRefCodec.encode(next.currentPdf!!),
                editingPayloadRef = ArtifactRefCodec.encode(next.payload!!),
                signatureSnapshotRef = null,
                thumbnailUri = ArtifactRefCodec.encode(next.thumbnail!!),
                requiresSignature = false
            ),
            database.documentsDao().getById(DOCUMENT_ID)
        )
    }

    /** `requiresSignature && !clears` before; `clears ? false : requiresSignature` now. Same table. */
    @Test fun aSignatureRequestIsClearedOnlyWhenThePublicationClearsIt() = runBlocking {
        listOf(true to true, true to false, false to true, false to false).forEachIndexed { index, (requested, clears) ->
            val documentId = 100L + index
            database.documentsDao().insert(baseEntity().copy(id = documentId, requiresSignature = requested))
            val row = requireNotNull(rows.read(documentId))
            val published = database.withTransaction {
                rows.publishWithinTransaction(
                    row,
                    RevisionPublication(1, null, null, null, null, clearsSignatureRequest = clears),
                    ArtifactRetirementPlan("retire-$index", emptyList(), emptyList())
                )
            }
            assertTrue(published)
            assertEquals(
                "requested=$requested clears=$clears",
                requested && !clears,
                database.documentsDao().getById(documentId)?.requiresSignature
            )
        }
    }

    @Test fun aMalformedRevisionReadsAsInvalid() = runBlocking {
        database.documentsDao().insert(baseEntity().copy(revisionNumber = 1, currentPdfRef = ArtifactRefCodec.encode(current)))
        val row = requireNotNull(rows.read(DOCUMENT_ID))
        assertFalse("a current result without its payload is never extended", row.isValid)
        assertNull(row.signatureRef)
    }

    private suspend fun insertRevision(requiresSignature: Boolean) {
        database.documentsDao().insert(
            baseEntity().copy(
                requiresSignature = requiresSignature,
                thumbnailUri = ArtifactRefCodec.encode(thumbnail),
                revisionNumber = 1,
                currentPdfRef = ArtifactRefCodec.encode(current),
                editingPayloadRef = ArtifactRefCodec.encode(payload),
                signatureSnapshotRef = ArtifactRefCodec.encode(signature)
            )
        )
    }

    private fun baseEntity() = DocumentEntity(
        id = DOCUMENT_ID, fileName = "Document.pdf", fileUri = ArtifactRefCodec.encode(source),
        thumbnailUri = null, createdAt = 1, pageCount = 1
    )

    private fun <T : ArtifactRef> registered(ref: T): T = ref.also {
        runBlocking {
            database.artifactRegistryDao().insert(
                ArtifactRegistryEntity(it.id.value, it.kind.token, "REGISTERED", "${it.kind.token}-${it.id.value}", updatedAt = 1)
            )
        }
    }

    private fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))

    private companion object {
        const val DOCUMENT_ID = 7L
    }
}
