package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactKind
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import java.io.File

/**
 * Files addressed either by the caller's plaintext path or by a storage key, so a test can tell
 * "the copy survived" apart from "the source survived" — the distinction every rollback branch
 * turns on.
 */
internal class FakeSecureDocumentStore : SecureDocumentStore {
    override fun saveTextArtifact(documentId: Long, kind: SecureTextArtifactKind, text: String): String? =
        error("text artifact call on a PDF-only test double")

    override fun readTextArtifact(ref: String?): String? = error("text artifact call on a PDF-only test double")

    override fun deleteTextArtifact(ref: String?): Boolean =
        error("text artifact call on a PDF-only test double")

    val copiedKinds = mutableListOf<ArtifactKind>()
    val deleted = mutableListOf<String>()
    private val files = mutableSetOf<String>()
    private val storageKeyPaths = mutableSetOf<String>()
    private val undeletable = mutableSetOf<String>()
    private var failingCopyKind: ArtifactKind? = null
    private val thumbnails = mutableMapOf<String, String>()

    /** Runs at the start of every copy whose source exists: a test can cancel, throw or observe there. */
    var onCopy: ((ArtifactKind) -> Unit)? = null

    fun produce(path: String) {
        files += path
    }

    fun rendersThumbnail(sourcePath: String, thumbnailPath: String) {
        // Keyed by the absolute form, because a caller that renders from a `File` handed to it by
        // the artifact store asks with the path that file resolved to.
        thumbnails[File(sourcePath).absolutePath] = thumbnailPath
    }

    fun failCopyOf(kind: ArtifactKind) {
        failingCopyKind = kind
    }

    fun refuseDeletionOf(path: String) {
        undeletable += path
    }

    fun storageKeyPaths(): List<String> = storageKeyPaths.sorted()

    fun existingFiles(): List<String> = files.sorted()

    fun storageKeyFilesLeft(): List<String> = storageKeyPaths.filter { it in files }.sorted()

    override fun artifactPath(storageKey: String, kind: ArtifactKind): String =
        "/secure/${kind.token}/$storageKey"

    override fun copyArtifactToStorageKey(
        sourcePath: String,
        storageKey: String,
        kind: ArtifactKind
    ): SecureArtifactCopyResult {
        if (sourcePath !in files) return SecureArtifactCopyResult.SourceMissing
        onCopy?.invoke(kind)
        if (kind == failingCopyKind) return SecureArtifactCopyResult.Failed
        copiedKinds += kind
        val destination = artifactPath(storageKey, kind)
        storageKeyPaths += destination
        files += destination
        return SecureArtifactCopyResult.Created
    }

    override fun exists(path: String): Boolean = path in files

    override fun deleteArtifact(path: String): Boolean {
        deleted += path
        // Like the real store, the answer is the end state: an undeletable path stays and says so.
        if (path !in undeletable) files -= path
        return path !in files
    }

    override fun savePdf(sourceUri: OperationalUri, fileName: String): String? = null
    override fun <T> withReadablePdf(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: (File) -> T
    ): T? = null

    override suspend fun <T> withReadablePdfSuspending(
        pdfPath: String,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): T? = null

    override fun createShareablePdfCopy(pdfPath: String, purpose: ReadablePdfPurpose): File? = null
    override fun isSecurePath(path: String): Boolean = false
    override fun validatePdf(pdfPath: String): PdfValidationResult =
        PdfValidationResult.Valid(pageCount = 1, sizeBytes = 1L)

    /** What a render of [pdfPath] produces, and the file it leaves behind when it does. */
    override fun generateThumbnail(pdfPath: String): String? =
        thumbnails[File(pdfPath).absolutePath]?.also { files += it }
    override fun createDocumentFile(fileName: String): File = File(fileName)
}
