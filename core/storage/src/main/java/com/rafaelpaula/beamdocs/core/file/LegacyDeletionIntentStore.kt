package com.rafaelpaula.beamdocs.core.file

import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStoreException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Durable, encrypted side-store for the one value the deletion journal may not hold: the raw
 * locator of a legacy artifact.
 *
 * Deleting a document has to survive a process death between "the row is gone" and "the file is
 * gone", which means the locator must outlive the row. It may not be written into Room, though —
 * a path in a database column is exactly the plaintext leak the privacy architecture forbids. So
 * Room keeps a random `intentId` and this store keeps the locator, encrypted, in a file whose name
 * is derived from that id. Nothing links the two but the id.
 *
 * The store never logs a locator, never puts one in an exception, and never hands one back as a
 * `String`: [read] returns a validated [File] or a reason it refused.
 */
interface LegacyDeletionIntentStore {
    /**
     * Encrypts [locator] under [intentId], to be called *before* the deleting transaction. The
     * payload is written atomically, so a crash leaves either nothing or a complete payload.
     */
    fun prepare(intentId: String, locator: String): LegacyDeletionIntentPrepareResult

    /** Reads back the target of [intentId], re-validating it against the allowed roots. */
    fun read(intentId: String): LegacyDeletionIntentReadResult

    /**
     * Removes the payload of [intentId]. Called after the file is confirmed gone, and to roll back
     * a [prepare] whose transaction never committed. Idempotent.
     */
    fun discard(intentId: String)
}

sealed interface LegacyDeletionIntentPrepareResult {
    /** The payload is on disk; the caller may now publish [intentId] transactionally. */
    data object Prepared : LegacyDeletionIntentPrepareResult

    /** The locator does not name a deletable app-private file. Nothing was written. */
    data object Quarantined : LegacyDeletionIntentPrepareResult

    /** Encryption or IO failed. Nothing usable was left behind. */
    data object Failed : LegacyDeletionIntentPrepareResult
}

sealed interface LegacyDeletionIntentReadResult {
    /** The payload decrypted to a target that is still under an allowed root. */
    class Readable internal constructor(val target: File) : LegacyDeletionIntentReadResult {
        /** Redacted on purpose: this type exists to keep the target out of logs. */
        override fun toString(): String = "Readable(target=<redacted>)"
    }

    /** No payload for this id. The intent has nothing left to do and may be closed. */
    data object Missing : LegacyDeletionIntentReadResult

    /** The key could not be used. Transient — the intent stays for the next attempt. */
    data object KeyUnavailable : LegacyDeletionIntentReadResult

    /**
     * The payload failed authentication or could not be parsed. The intent stays quarantined.
     *
     * A payload encrypted under a key this device no longer has is indistinguishable from a
     * tampered one — GCM reports both as a bad tag — so it lands here too. [KeyUnavailable] is
     * reserved for the cases the Keystore itself names.
     */
    data object Corrupt : LegacyDeletionIntentReadResult

    /** The payload decrypted, but its target is not one this app may delete. */
    data object Quarantined : LegacyDeletionIntentReadResult
}

@Singleton
class EncryptedLegacyDeletionIntentStore @Inject constructor(
    private val layout: LegacyDeletionStorageLayout,
    private val targetPolicy: LegacyDeletionTargetPolicy,
    private val cipher: DocumentEnvelopeCipher
) : LegacyDeletionIntentStore {

    override fun prepare(intentId: String, locator: String): LegacyDeletionIntentPrepareResult {
        if (!isValidIntentId(intentId)) return LegacyDeletionIntentPrepareResult.Failed
        val target = targetPolicy.canonicalTargetOf(locator)
            ?: return LegacyDeletionIntentPrepareResult.Quarantined

        val payload = payloadFile(intentId)
        val staging = File(payload.parentFile, payload.name + STAGING_SUFFIX)
        val plaintext = target.absolutePath.toByteArray(Charsets.UTF_8)
        return try {
            payload.parentFile?.mkdirs()
            staging.delete()
            cipher.encryptBytes(plaintext, staging)
            if (!staging.renameTo(payload)) {
                staging.delete()
                LegacyDeletionIntentPrepareResult.Failed
            } else {
                LegacyDeletionIntentPrepareResult.Prepared
            }
        } catch (exception: GeneralSecurityException) {
            staging.delete()
            LegacyDeletionIntentPrepareResult.Failed
        } catch (exception: IOException) {
            staging.delete()
            LegacyDeletionIntentPrepareResult.Failed
        } finally {
            plaintext.fill(0)
        }
    }

    override fun read(intentId: String): LegacyDeletionIntentReadResult {
        if (!isValidIntentId(intentId)) return LegacyDeletionIntentReadResult.Missing
        val payload = payloadFile(intentId)
        if (!payload.exists() || !payload.isFile) return LegacyDeletionIntentReadResult.Missing

        val plaintext = try {
            cipher.decryptBytes(payload)
        } catch (exception: AEADBadTagException) {
            return LegacyDeletionIntentReadResult.Corrupt
        } catch (exception: UnrecoverableKeyException) {
            return LegacyDeletionIntentReadResult.KeyUnavailable
        } catch (exception: KeyStoreException) {
            return LegacyDeletionIntentReadResult.KeyUnavailable
        } catch (exception: ProviderException) {
            // The Keystore daemon or the secure element is unavailable: retry later.
            return LegacyDeletionIntentReadResult.KeyUnavailable
        } catch (exception: GeneralSecurityException) {
            return LegacyDeletionIntentReadResult.Corrupt
        } catch (exception: IOException) {
            return LegacyDeletionIntentReadResult.Corrupt
        } catch (exception: IllegalStateException) {
            // Truncated or foreign envelope: the cipher reports these as errors, not exceptions.
            return LegacyDeletionIntentReadResult.Corrupt
        }

        return try {
            val locator = String(plaintext, Charsets.UTF_8).takeIf { it.isNotBlank() }
                ?: return LegacyDeletionIntentReadResult.Corrupt
            targetPolicy.canonicalTargetOf(locator)
                ?.let { LegacyDeletionIntentReadResult.Readable(it) }
                ?: LegacyDeletionIntentReadResult.Quarantined
        } finally {
            plaintext.fill(0)
        }
    }

    override fun discard(intentId: String) {
        if (!isValidIntentId(intentId)) return
        val payload = payloadFile(intentId)
        runCatching { payload.delete() }
        runCatching { File(payload.parentFile, payload.name + STAGING_SUFFIX).delete() }
    }

    private fun payloadFile(intentId: String): File =
        File(layout.payloadDir(), "$intentId.$PAYLOAD_EXTENSION")

    /**
     * The id becomes a file name, so it may not carry separators or `..`. Callers mint it randomly;
     * this check exists so a malformed id can never reach outside the payload directory.
     */
    private fun isValidIntentId(intentId: String): Boolean =
        intentId.length in MIN_ID_LENGTH..MAX_ID_LENGTH && intentId.all { it in ID_ALPHABET }

    private companion object {
        const val PAYLOAD_EXTENSION = "bdintent"
        const val STAGING_SUFFIX = ".part"
        const val MIN_ID_LENGTH = 8
        const val MAX_ID_LENGTH = 64
        val ID_ALPHABET = ('a'..'z') + ('A'..'Z') + ('0'..'9') + listOf('-', '_')
    }
}
