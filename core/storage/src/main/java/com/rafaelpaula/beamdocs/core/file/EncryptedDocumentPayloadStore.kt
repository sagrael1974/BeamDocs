package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What an encrypted payload holds; each kind has its own registry kind and plaintext bound. */
enum class EncryptedPayloadKind(val artifactKind: ArtifactKind, val maxBytes: Int) {
    /** The ordered editing elements of one revision. */
    EDITING_ELEMENTS(ArtifactKind.DOCUMENT_TEXT_ARTIFACT, 32 * 1024),

    /** The PNG of the one signature a revision owns, independent of the Settings signature. */
    SIGNATURE_SNAPSHOT(ArtifactKind.DOCUMENT_THUMBNAIL, 8 * 1024 * 1024)
}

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
    fun write(storageKey: String, bytes: ByteArray): Boolean =
        write(storageKey, EncryptedPayloadKind.EDITING_ELEMENTS, bytes)

    fun read(storageKey: String): ByteArray? = read(storageKey, EncryptedPayloadKind.EDITING_ELEMENTS)

    @Synchronized
    fun write(storageKey: String, kind: EncryptedPayloadKind, bytes: ByteArray): Boolean {
        if (bytes.isEmpty() || bytes.size > kind.maxBytes) return false
        val destination = fileOf(storageKey, kind) ?: return false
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

    fun read(storageKey: String, kind: EncryptedPayloadKind): ByteArray? {
        val file = fileOf(storageKey, kind) ?: return null
        return try {
            if (!file.isFile || file.length() !in 1..kind.maxEncryptedBytes || !cipher.isEncrypted(file)) {
                return null
            }
            cipher.decryptBytes(file).let { bytes ->
                if (bytes.isNotEmpty() && bytes.size <= kind.maxBytes) bytes else {
                    bytes.fill(0)
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fileOf(storageKey: String, kind: EncryptedPayloadKind): File? =
        documentStore.artifactPath(storageKey, kind.artifactKind)?.let(::File)

    private val EncryptedPayloadKind.maxEncryptedBytes: Long get() = maxBytes + ENVELOPE_OVERHEAD

    companion object {
        val MAX_BYTES = EncryptedPayloadKind.EDITING_ELEMENTS.maxBytes
        private const val ENVELOPE_OVERHEAD = 256L
    }
}
