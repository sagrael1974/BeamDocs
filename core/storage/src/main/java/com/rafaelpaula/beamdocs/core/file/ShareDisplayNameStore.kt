package com.rafaelpaula.beamdocs.core.file

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStoreException
import java.security.ProviderException
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.AEADBadTagException

/**
 * Short-lived, encrypted record of the file name a recipient should see for one shared PDF.
 *
 * A share URI names a cache file whose name is opaque on purpose, and the recipient may query the
 * provider after BeamDocs' process has died. So the title has to outlive the process without ever
 * reaching the disk, a URI or a log in plaintext: the URI carries a random token, and this store
 * keeps `token -> name` encrypted under the document envelope cipher for [TTL_MILLIS].
 *
 * The files live in `cacheDir/ShareDisplayNames`, outside every FileProvider root. Clearing the app
 * cache loses them, and a recipient then sees the provider's fallback name - the guarantee covers
 * a process restart, not a cache wipe.
 */
interface ShareDisplayNameStore {
    /** Publishes [displayName] for the PDF behind [sharedUri]; the token exists only on success. */
    fun publish(displayName: String, sharedUri: String): ShareDisplayNamePublishResult

    /** The name published under [token], if it is still valid and was published for [sharedUri]. */
    fun read(token: String, sharedUri: String): ShareDisplayNameReadResult

    /** Removes the entry of [token]. Idempotent, and a no-op for a malformed token. */
    fun discard(token: String)

    /** Deletes expired entries and interrupted writes by file age, without decrypting anything. */
    fun sweepExpired()

    companion object {
        /** Exactly ten minutes: long enough to pick a chat, short enough to hold nothing for long. */
        const val TTL_MILLIS = 10 * 60 * 1000L
    }
}

sealed interface ShareDisplayNamePublishResult {
    class Published(val token: String, val expiresAtMillis: Long) : ShareDisplayNamePublishResult {
        override fun toString(): String = "Published(token=<redacted>, expiresAtMillis=$expiresAtMillis)"
    }

    /** The name is not a finished PDF file name. Nothing was written. */
    data object Rejected : ShareDisplayNamePublishResult

    /** Every slot holds a live entry. Live entries are never evicted to make room. */
    data object CapacityReached : ShareDisplayNamePublishResult

    /** The Keystore key could not be used. Nothing was written. */
    data object KeyUnavailable : ShareDisplayNamePublishResult

    /** Encryption or IO failed. Nothing was left behind. */
    data object Failed : ShareDisplayNamePublishResult
}

sealed interface ShareDisplayNameReadResult {
    class Readable(val displayName: String) : ShareDisplayNameReadResult {
        override fun toString(): String = "Readable(displayName=<redacted>)"
    }

    data object Missing : ShareDisplayNameReadResult

    /** Outside `[createdAt, expiresAt)`, including a clock set back before the entry was written. */
    data object Expired : ShareDisplayNameReadResult

    /** The token is real, but it was published for a different URI. */
    data object UriMismatch : ShareDisplayNameReadResult

    /** The key could not be used. The entry is kept: this is not corruption. */
    data object KeyUnavailable : ShareDisplayNameReadResult

    /** Failed authentication, too large, malformed, or stored under another token's file name. */
    data object Corrupt : ShareDisplayNameReadResult
}

/**
 * Every instance over the same directory shares one lock and one sweep schedule, so a provider
 * that builds its own instance after a cold start still serializes with the one that writes.
 * Publishing holds the lock from the capacity check to the rename, which is also why the sweep may
 * treat every `.part` file it finds as an interrupted write.
 *
 * [now], [random], [syncFile] and [maxEntries] are test seams.
 */
class EncryptedShareDisplayNameStore internal constructor(
    cacheDir: File,
    private val cipher: DocumentEnvelopeCipher,
    private val now: () -> Long,
    private val random: SecureRandom,
    private val syncFile: (File) -> Unit,
    private val maxEntries: Int
) : ShareDisplayNameStore {

    constructor(cacheDir: File, cipher: DocumentEnvelopeCipher, clock: Clock) : this(
        cacheDir = cacheDir,
        cipher = cipher,
        now = clock::millis,
        random = SecureRandom(),
        syncFile = ::fsync,
        maxEntries = MAX_ENTRIES
    )

    private val directory = File(cacheDir, DIRECTORY)
    private val shared = directoryStates.getOrPut(directory.absolutePath) { DirectoryState() }

    override fun publish(displayName: String, sharedUri: String): ShareDisplayNamePublishResult {
        if (!ShareDisplayNameRules.isFinalName(displayName)) return ShareDisplayNamePublishResult.Rejected
        val createdAt = now()
        synchronized(shared.lock) {
            sweepIfDue(createdAt)
            directory.mkdirs()
            if (publishedEntryCount() >= maxEntries) return ShareDisplayNamePublishResult.CapacityReached
            val token = unusedToken() ?: return ShareDisplayNamePublishResult.Failed
            val entry = ShareDisplayNameEntry(
                token = token,
                displayName = displayName,
                createdAtMillis = createdAt,
                expiresAtMillis = createdAt + ShareDisplayNameStore.TTL_MILLIS,
                baseUriSha256 = ShareBaseUri.sha256(sharedUri)
            )
            return write(entry)
        }
    }

    override fun read(token: String, sharedUri: String): ShareDisplayNameReadResult {
        if (!ShareDisplayNameToken.isValid(token)) return ShareDisplayNameReadResult.Missing
        val readAt = now()
        synchronized(shared.lock) {
            val file = entryFile(token)
            if (!file.isFile) return ShareDisplayNameReadResult.Missing
            if (file.length() > MAX_CIPHERTEXT_BYTES) return ShareDisplayNameReadResult.Corrupt
            val plaintext = try {
                cipher.decryptBytes(file)
            } catch (exception: AEADBadTagException) {
                return ShareDisplayNameReadResult.Corrupt
            } catch (exception: UnrecoverableKeyException) {
                return ShareDisplayNameReadResult.KeyUnavailable
            } catch (exception: KeyStoreException) {
                return ShareDisplayNameReadResult.KeyUnavailable
            } catch (exception: ProviderException) {
                return ShareDisplayNameReadResult.KeyUnavailable
            } catch (exception: GeneralSecurityException) {
                return ShareDisplayNameReadResult.Corrupt
            } catch (exception: IOException) {
                return ShareDisplayNameReadResult.Corrupt
            } catch (exception: IllegalStateException) {
                // Truncated or foreign envelope: the cipher reports these as errors.
                return ShareDisplayNameReadResult.Corrupt
            }
            try {
                val entry = ShareDisplayNameEntryCodec.decode(plaintext)
                return when {
                    entry == null || entry.token != token -> ShareDisplayNameReadResult.Corrupt
                    !entry.baseUriSha256.contentEquals(ShareBaseUri.sha256(sharedUri)) ->
                        ShareDisplayNameReadResult.UriMismatch
                    entry.expiresAtMillis - entry.createdAtMillis != ShareDisplayNameStore.TTL_MILLIS ->
                        ShareDisplayNameReadResult.Corrupt
                    !entry.isValidAt(readAt) -> ShareDisplayNameReadResult.Expired
                    else -> ShareDisplayNameReadResult.Readable(entry.displayName)
                }
            } finally {
                plaintext.fill(0)
            }
        }
    }

    override fun discard(token: String) {
        if (!ShareDisplayNameToken.isValid(token)) return
        synchronized(shared.lock) {
            runCatching { entryFile(token).delete() }
            runCatching { stagingFile(token).delete() }
        }
    }

    override fun sweepExpired() {
        val sweptAt = now()
        synchronized(shared.lock) { sweep(sweptAt) }
    }

    private fun write(entry: ShareDisplayNameEntry): ShareDisplayNamePublishResult {
        val staging = stagingFile(entry.token)
        val plaintext = ShareDisplayNameEntryCodec.encode(entry)
        return try {
            cipher.encryptBytes(plaintext, staging)
            if (staging.length() > MAX_CIPHERTEXT_BYTES) {
                staging.delete()
                return ShareDisplayNamePublishResult.Failed
            }
            syncFile(staging)
            // The sweep ages entries by file time, so the file carries the entry's own clock.
            staging.setLastModified(entry.createdAtMillis)
            if (staging.renameTo(entryFile(entry.token))) {
                ShareDisplayNamePublishResult.Published(entry.token, entry.expiresAtMillis)
            } else {
                staging.delete()
                ShareDisplayNamePublishResult.Failed
            }
        } catch (exception: UnrecoverableKeyException) {
            staging.delete()
            ShareDisplayNamePublishResult.KeyUnavailable
        } catch (exception: KeyStoreException) {
            staging.delete()
            ShareDisplayNamePublishResult.KeyUnavailable
        } catch (exception: ProviderException) {
            staging.delete()
            ShareDisplayNamePublishResult.KeyUnavailable
        } catch (exception: GeneralSecurityException) {
            staging.delete()
            ShareDisplayNamePublishResult.Failed
        } catch (exception: IOException) {
            staging.delete()
            ShareDisplayNamePublishResult.Failed
        } catch (exception: IllegalStateException) {
            staging.delete()
            ShareDisplayNamePublishResult.Failed
        } catch (exception: IllegalArgumentException) {
            staging.delete()
            ShareDisplayNamePublishResult.Failed
        } finally {
            plaintext.fill(0)
        }
    }

    /** The first write of a process sweeps, then at most once a minute, or when the clock went back. */
    private fun sweepIfDue(nowMillis: Long) {
        val last = shared.lastSweepAtMillis
        if (last == null || nowMillis < last || nowMillis - last >= SWEEP_THROTTLE_MILLIS) {
            sweep(nowMillis)
        }
    }

    private fun sweep(nowMillis: Long) {
        shared.lastSweepAtMillis = nowMillis
        val files = runCatching { directory.listFiles() }.getOrNull() ?: return
        files.forEach { file ->
            when {
                isStagingFile(file.name) -> runCatching { file.delete() }
                isEntryFile(file.name) && isStale(file, nowMillis) -> runCatching { file.delete() }
            }
        }
    }

    /**
     * Older than the TTL, or dated further ahead than the TTL: after the clock went back that far
     * the entry cannot be valid now. A file whose age cannot be read is kept.
     */
    private fun isStale(file: File, nowMillis: Long): Boolean {
        val writtenAt = runCatching { file.lastModified() }.getOrDefault(0L)
        if (writtenAt == 0L) return false
        return nowMillis - writtenAt >= ShareDisplayNameStore.TTL_MILLIS ||
            writtenAt - nowMillis > ShareDisplayNameStore.TTL_MILLIS
    }

    private fun publishedEntryCount(): Int =
        runCatching { directory.list() }.getOrNull()?.count(::isEntryFile) ?: 0

    private fun unusedToken(): String? {
        repeat(TOKEN_ATTEMPTS) {
            val token = ShareDisplayNameToken.generate(random)
            if (!entryFile(token).exists() && !stagingFile(token).exists()) return token
        }
        return null
    }

    private fun isEntryFile(name: String): Boolean =
        name.endsWith(ENTRY_SUFFIX) && ShareDisplayNameToken.isValid(name.removeSuffix(ENTRY_SUFFIX))

    private fun isStagingFile(name: String): Boolean =
        name.endsWith(STAGING_SUFFIX) && isEntryFile(name.removeSuffix(STAGING_SUFFIX))

    private fun entryFile(token: String): File = File(directory, token + ENTRY_SUFFIX)

    private fun stagingFile(token: String): File = File(directory, token + ENTRY_SUFFIX + STAGING_SUFFIX)

    private class DirectoryState {
        val lock = Any()
        var lastSweepAtMillis: Long? = null
    }

    internal companion object {
        const val DIRECTORY = "ShareDisplayNames"
        const val MAX_ENTRIES = 4096
        const val MAX_CIPHERTEXT_BYTES = 8 * 1024L
        const val SWEEP_THROTTLE_MILLIS = 60 * 1000L
        private const val ENTRY_SUFFIX = ".bdname"
        private const val STAGING_SUFFIX = ".part"
        private const val TOKEN_ATTEMPTS = 4

        private val directoryStates = ConcurrentHashMap<String, DirectoryState>()

        private fun fsync(file: File) {
            FileOutputStream(file, true).use { output -> output.fd.sync() }
        }
    }
}
