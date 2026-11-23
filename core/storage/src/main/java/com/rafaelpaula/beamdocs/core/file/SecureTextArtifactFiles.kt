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
    private val privacyLogger: PrivacyLogger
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
            secureFile.delete()
            privacyLogger.error(SafeErrorCode.of("secure_text_artifact_write_failed"))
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

    fun delete(ref: String?) {
        if (ref.isNullOrBlank()) return
        val artifactFile = File(ref)
        if (cipher.isEncrypted(artifactFile)) {
            runCatching { artifactFile.delete() }
                .onFailure { privacyLogger.error(SafeErrorCode.of("secure_text_artifact_delete_failed")) }
        }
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
}
