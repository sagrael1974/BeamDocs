package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.*
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.repository.BackupSnapshotRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.mockito.kotlin.*

class RevisionBackupSnapshotTest {
    @Test fun backupCapturesDistinctSourceCurrentAndEditingAssetsInOneRealRoomSnapshot() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val source = DocumentPdfRef(id(1))
            val current = DocumentPdfRef(id(2))
            val payload = DocumentTextArtifactRef(id(3))
            val signature = DocumentThumbnailRef(id(4))
            val store = mock<SecureDocumentStore>()
            val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
            val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
            database.artifactRegistryDao().insert(ArtifactRegistryEntity(current.id.value, "dpdf", "AVAILABLE", "current-key", updatedAt = 1))
            whenever(store.artifactPath("current-key", ArtifactKind.DOCUMENT_PDF)).thenReturn("/current.pdf")
            database.artifactRegistryDao().insert(ArtifactRegistryEntity(source.id.value, "dpdf", "AVAILABLE", "source-key", updatedAt = 1))
            whenever(store.artifactPath("source-key", ArtifactKind.DOCUMENT_PDF)).thenReturn("/source.pdf")
            database.documentsDao().insert(DocumentEntity(
                id = 7, fileName = "Document.pdf", fileUri = ArtifactRefCodec.encode(source), thumbnailUri = null,
                createdAt = 1, pageCount = 1, revisionNumber = 3, currentPdfRef = ArtifactRefCodec.encode(current),
                editingPayloadRef = ArtifactRefCodec.encode(payload), signatureSnapshotRef = ArtifactRefCodec.encode(signature)
            ))
            val locators = LegacyArtifactLocatorResolver(registry)
            val paths = DocumentArtifactPaths(locators, ArtifactReadPathResolver(locators, ArtifactStoragePathResolver(registry, store), mock()))
            val selector = DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators, registry), paths, store, dispatchers)
            val snapshot = BackupSnapshotRepositoryImpl(database, database.documentsDao(), database.folderDao(),
                database.documentReminderDao(), selector, paths, dispatchers).snapshot()
            val revision = requireNotNull(snapshot.documentRevisions[7])
            assertEquals(source, revision.source)
            assertEquals(current, revision.current)
            assertEquals(payload, revision.elements)
            assertEquals(signature, revision.signature)
            assertEquals(3L, revision.revision)
            assertEquals("/current.pdf", snapshot.documents.single().currentPdfPath)
            assertEquals(ArtifactRefCodec.encode(current), snapshot.documentArtifactRefs[7])
            assertEquals(mapOf(7L to "/source.pdf"), snapshot.sourcePdfPaths)
        } finally {
            database.close()
        }
    }
    private fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))
}
