package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RevisionArtifactOwnershipTest {
    @Test fun recoveryRecognizesEveryRevisionRefUntilTheDocumentIsDeleted() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val refs = (0..5).map { "owned-ref-$it" }
            val id = database.documentsDao().insert(DocumentEntity(
                fileName = "Document.pdf", fileUri = refs[0], thumbnailUri = refs[1], createdAt = 1, pageCount = 1,
                revisionNumber = 2, currentPdfRef = refs[2], editingPayloadRef = refs[3],
                signatureSnapshotRef = refs[4], sourceThumbnailRef = refs[5]
            ))
            refs.forEach { assertTrue(database.artifactOwnerReferenceDao().documentsReference(it)) }
            assertFalse(database.artifactOwnerReferenceDao().documentsReference("unowned"))
            database.documentsDao().deleteByIds(listOf(id))
            refs.forEach { assertFalse(database.artifactOwnerReferenceDao().documentsReference(it)) }
        } finally {
            database.close()
        }
    }
}
