package com.rafaelpaula.beamdocs.documents.data.local.artifact

import android.database.sqlite.SQLiteConstraintException
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever

class RestoredArtifactRegistryWriterTest {

    private val dao: ArtifactRegistryDao = mock()

    @Test
    fun mintPendingForRestoredDocument_retriesDeletedIdAndKeepsItTerminal() = runTest {
        val deletedId = "00000000-0000-4000-8000-000000000001"
        val pdfId = "00000000-0000-4000-8000-000000000002"
        val thumbnailId = "00000000-0000-4000-8000-000000000003"
        whenever(dao.getById(deletedId)).thenReturn(
            ArtifactRegistryEntity(
                artifactId = deletedId,
                kind = ArtifactKind.DOCUMENT_PDF.token,
                state = ArtifactState.DELETED.name,
                updatedAt = 1L
            )
        )
        whenever(dao.getById(pdfId)).thenReturn(null)
        whenever(dao.getById(thumbnailId)).thenReturn(null)

        writer(deletedId, pdfId, thumbnailId).mintPendingForRestoredDocument(
            documentId = 42L,
            hasThumbnail = true
        )

        verify(dao).getById(deletedId)
        verify(dao).insert(
            ArtifactRegistryEntity(
                artifactId = pdfId,
                kind = ArtifactKind.DOCUMENT_PDF.token,
                state = ArtifactState.MIGRATION_PENDING.name,
                ownerType = ArtifactOwnerType.DOCUMENT_PDF.name,
                ownerId = "42",
                updatedAt = 10L
            )
        )
        verify(dao).insert(
            ArtifactRegistryEntity(
                artifactId = thumbnailId,
                kind = ArtifactKind.DOCUMENT_THUMBNAIL.token,
                state = ArtifactState.MIGRATION_PENDING.name,
                ownerType = ArtifactOwnerType.DOCUMENT_THUMBNAIL.name,
                ownerId = "42",
                updatedAt = 10L
            )
        )
    }

    @Test
    fun mintPendingForRestoredDocument_retriesAnInsertTimeIdCollision() = runTest {
        val collidedId = "00000000-0000-4000-8000-000000000005"
        val freshId = "00000000-0000-4000-8000-000000000006"
        whenever(dao.getById(collidedId)).thenReturn(
            null,
            ArtifactRegistryEntity(
                artifactId = collidedId,
                kind = ArtifactKind.DOCUMENT_PDF.token,
                state = ArtifactState.DELETED.name,
                updatedAt = 1L
            )
        )
        whenever(dao.getById(freshId)).thenReturn(null)
        var inserts = 0
        doAnswer {
            if (inserts++ == 0) throw SQLiteConstraintException()
            null
        }.whenever(dao).insert(any())

        writer(collidedId, freshId).mintPendingForRestoredDocument(
            documentId = 5L,
            hasThumbnail = false
        )

        verify(dao).insert(
            ArtifactRegistryEntity(
                artifactId = freshId,
                kind = ArtifactKind.DOCUMENT_PDF.token,
                state = ArtifactState.MIGRATION_PENDING.name,
                ownerType = ArtifactOwnerType.DOCUMENT_PDF.name,
                ownerId = "5",
                updatedAt = 10L
            )
        )
    }

    @Test
    fun mintPendingForRestoredDocument_skipsThumbnailWhenThereIsNoStoredLocator() = runTest {
        val pdfId = "00000000-0000-4000-8000-000000000004"
        whenever(dao.getById(pdfId)).thenReturn(null)

        writer(pdfId).mintPendingForRestoredDocument(documentId = 7L, hasThumbnail = false)

        verify(dao).getById(pdfId)
        verify(dao).insert(
            ArtifactRegistryEntity(
                artifactId = pdfId,
                kind = ArtifactKind.DOCUMENT_PDF.token,
                state = ArtifactState.MIGRATION_PENDING.name,
                ownerType = ArtifactOwnerType.DOCUMENT_PDF.name,
                ownerId = "7",
                updatedAt = 10L
            )
        )
        verifyNoMoreInteractions(dao)
    }

    private fun writer(vararg ids: String): RestoredArtifactRegistryWriter {
        val iterator = ids.iterator()
        return RestoredArtifactRegistryWriter(
            artifactRegistryDao = dao,
            artifactIdFactory = ArtifactIdFactory { ArtifactId(iterator.next()) },
            nowMillis = { 10L }
        )
    }
}
