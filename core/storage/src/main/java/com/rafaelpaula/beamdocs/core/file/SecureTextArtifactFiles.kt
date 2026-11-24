package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import java.io.File

/**
 * The encrypted files behind a document's OCR text, entities and segments.
 *
 * These carry the most revealing content the app holds: the full text of a scanned document. Two
 * consequences shape everything here. Nothing is ever logged but a code — no ref, no length, no
 * excerpt. And the plaintext only ever exists as a temporary file that is deleted in the same
 * `also` block that produced it, on the failure path as well as the success one, so an exception
 * cannot leave decrypted OCR text sitting in the cache directory.
 *
 * A ref that is not an encrypted file is returned as-is: the columns held inline text before the
 * artifacts existed, and a read has no way to tell an old row apart other than by looking.
 */
internal class SecureTextArtifactFiles(
    private val filesDir: File,
    private val cacheDir: File,
    private val cipher: DocumentEnvelopeCipher,
    private val privacyLogger: PrivacyLogger,
    private val deleteFile: (File) -> Boolean,
    private val fileExists: (File) -> Boolean
) {

    fun save(documentId: Long, kind: SecureTextArtifactKind, text: String): String? {
        if (text.isBlank()) return null
        val secureFile = artifactFileFor(documentId, kind)
        val plainTemp = File(cacheDir, SecureTextArtifactNaming.plaintextTempName(secureFile.name))
        return runCatching {
            plainTemp.writeText(text, Charsets.UTF_8)
            cipher.encrypt(plainTemp, secureFile)
            secureFile.absolutePath
        }.onFailure {
            privacyLogger.error(SafeErrorCode.of("secure_text_artifact_write_failed"))
            // A half-written file is ours whatever its header says. If it stays, its name still
            // carries the document id, so the orphan sweep takes it once the write is settled.
            deleteToEndState(secureFile)
        }.also {
            plainTemp.delete()
        }.getOrNull()
    }

    fun read(ref: String?): String? {
        if (ref.isNullOrBlank()) return null
        val artifactFile = File(ref)
        if (!cipher.isEncrypted(artifactFile)) return ref
        val plainTemp = File(cacheDir, SecureTextArtifactNaming.plaintextTempName(artifactFile.name))
        return runCatching {
            cipher.decrypt(artifactFile, plainTemp)
            plainTemp.readText(Charsets.UTF_8)
        }.onFailure {
            privacyLogger.error(SafeErrorCode.of("secure_text_artifact_read_failed"))
        }.also {
            plainTemp.delete()
        }.getOrNull()
    }

    /**
     * Deletes the encrypted text artifact [ref] names and answers whether nothing of it is left: the
     * end state, as `deleteArtifact` answers it since SEC2c. A value that names an existing file this
     * store did not encrypt -- inline text, a legacy or corrupt value -- is never deleted and is not
     * a failure, so it answers `true` without a log (SEC2j ruling O1).
     */
    fun delete(ref: String?): Boolean {
        if (ref.isNullOrBlank()) return true
        val artifactFile = File(ref)
        val encrypted = runCatching { cipher.isEncrypted(artifactFile) }.getOrElse {
            privacyLogger.error(SafeErrorCode.of(DELETE_FAILED))
            return false
        }
        // Not encrypted covers a missing file too: nothing of ours is there.
        if (!encrypted) return true
        return deleteToEndState(artifactFile)
    }

    /** One safe code when [file] stays; never a path, a document id or a kind. */
    private fun deleteToEndState(file: File): Boolean {
        runCatching { if (fileExists(file)) deleteFile(file) }
        // The answer is the end state: delete() also says false when another cleaner won the race.
        val gone = runCatching { !fileExists(file) }.getOrDefault(false)
        if (!gone) privacyLogger.error(SafeErrorCode.of(DELETE_FAILED))
        return gone
    }

    private fun artifactFileFor(documentId: Long, kind: SecureTextArtifactKind): File {
        val dir = File(filesDir, SecureTextArtifactNaming.DIRECTORY).also { it.mkdirs() }
        val safeKind = kind.name.lowercase()
        val uniqueName = FileNamingUtils.getUniqueName(
            "document_${documentId}_$safeKind.${SecureTextArtifactNaming.EXTENSION}"
        ) { name ->
            File(dir, name).exists()
        }
        return File(dir, uniqueName)
    }

    private companion object {
        const val DELETE_FAILED = "secure_text_artifact_delete_failed"
    }
}
