package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Small encrypted document payloads under registry-owned storage keys. No inline/plaintext fallback.
 * The data owner reserves/journals the key before writing and publishes its ref after validation.
 * Blocking file/crypto work: call on the repository IO dispatcher.
 */
@Singleton
class EncryptedDocumentPayloadStore @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val cipher: DocumentEnvelopeCipher
) {
    @Synchronized
    fun write(storageKey: String, bytes: ByteArray): Boolean {
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return false
        val destination = fileOf(storageKey) ?: return false
        if (destination.exists()) return false
        destination.parentFile?.mkdirs()
        val temporary = File(destination.parentFile, "${destination.name}.${UUID.randomUUID()}.tmp")
        return try {
            cipher.encryptBytes(bytes, temporary)
            !destination.exists() && temporary.renameTo(destination)
        } catch (_: Exception) {
            false
        } finally {
            temporary.delete()
        }
    }

    fun read(storageKey: String): ByteArray? {
        val file = fileOf(storageKey) ?: return null
        return try {
            if (!file.isFile || file.length() !in 1..MAX_ENCRYPTED_BYTES || !cipher.isEncrypted(file)) {
                return null
            }
            cipher.decryptBytes(file).let { bytes ->
                if (bytes.isNotEmpty() && bytes.size <= MAX_BYTES) bytes else {
                    bytes.fill(0)
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fileOf(storageKey: String): File? =
        documentStore.artifactPath(storageKey, ArtifactKind.DOCUMENT_TEXT_ARTIFACT)?.let(::File)

    companion object {
        const val MAX_BYTES = 32 * 1024
        private const val MAX_ENCRYPTED_BYTES = MAX_BYTES + 256L
    }
}
