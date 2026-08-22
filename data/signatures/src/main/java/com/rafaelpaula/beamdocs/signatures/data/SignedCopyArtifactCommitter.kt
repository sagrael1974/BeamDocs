package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitFailure
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentCommitResult
import javax.inject.Inject
import javax.inject.Singleton

/** The signing-local view of the ref-first document commit. */
interface SignedCopyArtifactCommitter {
    suspend fun commit(
        pdfSourcePath: String,
        thumbnailSourcePath: String?,
        writeRow: suspend (pdfRef: String, thumbnailRef: String?) -> Long?
    ): SignedCopyCommitResult
}

sealed interface SignedCopyCommitResult {
    data class Committed(val documentId: Long) : SignedCopyCommitResult
    data object ArtifactWriteFailed : SignedCopyCommitResult
    data object RowNotWritten : SignedCopyCommitResult
}

@Singleton
class DocumentArtifactSignedCopyCommitter @Inject constructor(
    private val committer: DocumentArtifactCommitter
) : SignedCopyArtifactCommitter {
    override suspend fun commit(
        pdfSourcePath: String,
        thumbnailSourcePath: String?,
        writeRow: suspend (pdfRef: String, thumbnailRef: String?) -> Long?
    ): SignedCopyCommitResult = when (
        val result = committer.commit(pdfSourcePath, thumbnailSourcePath, writeRow)
    ) {
        is DocumentCommitResult.Committed -> SignedCopyCommitResult.Committed(result.value)
        is DocumentCommitResult.Failed -> when (result.reason) {
            DocumentCommitFailure.RESERVATION_FAILED,
            DocumentCommitFailure.COPY_FAILED -> SignedCopyCommitResult.ArtifactWriteFailed
            DocumentCommitFailure.ROW_NOT_WRITTEN -> SignedCopyCommitResult.RowNotWritten
        }
    }
}
