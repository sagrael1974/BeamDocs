package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import java.io.Closeable
import java.io.OutputStream
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * One archive key, derived once and reused for every entry.
 *
 * PBKDF2 is calibrated to ~500 ms, so deriving per entry would add half a second per document on
 * both the create and the restore path. The key material lives only inside this object and is wiped
 * in [close].
 */
internal class BdbakArchiveCipher private constructor(
    private val keyBytes: ByteArray
) : Closeable {
    fun encrypt(nonce: ByteArray, aad: ByteArray, plainBytes: ByteArray): ByteArray =
        Cipher.getInstance(AES_GCM).apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, AES), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(aad)
        }.doFinal(plainBytes)

    fun decrypt(nonce: ByteArray, aad: ByteArray, cipherText: ByteArray): ByteArray =
        Cipher.getInstance(AES_GCM).apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, AES), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(aad)
        }.doFinal(cipherText)

    override fun close() {
        keyBytes.fill(0)
    }

    companion object {
        private const val AES = "AES"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128
        private val NUL_CHAR = Char(0)

        fun derive(
            password: WipeablePassword,
            salt: ByteArray,
            kdfParams: BdbakKdfParams
        ): BdbakArchiveCipher {
            val passwordCopy = password.useCopy()
            return try {
                val spec = PBEKeySpec(
                    passwordCopy,
                    salt,
                    kdfParams.iterations,
                    BdbakEncryptedBackupCreator.KEY_BITS
                )
                BdbakArchiveCipher(
                    SecretKeyFactory.getInstance(BdbakEncryptedBackupCreator.KDF_JCA_ALGORITHM)
                        .generateSecret(spec)
                        .encoded
                )
            } finally {
                passwordCopy.fill(NUL_CHAR)
            }
        }
    }
}

/** One planned archive entry. Its exact plaintext size is known before anything is encrypted. */
internal data class BdbakEntryPlan(
    val ref: String,
    val kind: String,
    val byteSize: Long,
    val createdAt: Long,
    val folderRef: String? = null
)

/**
 * Writes an encrypted archive straight into [OutputStream], one entry at a time.
 *
 * The manifest binds every entry's exact plaintext size and is authenticated into each entry's AAD,
 * so it must be serialized before the first byte is encrypted — hence the plan/`byteSize` contract.
 * Memory never exceeds one document payload plus its ciphertext.
 */
internal class BdbakStreamingArchiveWriter(
    private val random: SecureRandom = SecureRandom()
) {
    suspend fun write(
        output: OutputStream,
        password: WipeablePassword,
        appVersion: String,
        createdAt: Long,
        plan: List<BdbakEntryPlan>,
        kdfParams: BdbakKdfParams = BdbakEncryptedBackupCreator.defaultKdfParams(),
        readPlaintext: suspend (BdbakEntryPlan) -> ByteArray?
    ): BdbakStreamWriteResult {
        if (plan.isEmpty()) return BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.EMPTY)
        if (plan.size > BdbakFormatLimits.MAX_ENTRY_COUNT) {
            return BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.TOO_MANY_ENTRIES)
        }

        val salt = randomBytes(kdfParams.saltBytes)
        val header = BdbakHeader(
            kdfAlgorithm = BdbakEncryptedBackupCreator.KDF_ALGORITHM,
            kdfParams = kdfParams,
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            archiveNonceBase64 = Base64.getEncoder().encodeToString(randomBytes(BDBAK_ENTRY_NONCE_BYTES))
        )
        val manifest = BdbakManifest(
            appVersion = appVersion,
            createdAt = createdAt,
            entries = plan.map { entry ->
                BdbakManifestEntry(
                    ref = entry.ref,
                    kind = entry.kind,
                    byteSize = entry.byteSize,
                    createdAt = entry.createdAt,
                    folderRef = entry.folderRef
                )
            }
        )
        val head = when (val encoded = BdbakArchiveCodec.encodeHead(header, manifest)) {
            is BdbakEncodeHeadResult.Success -> encoded.head
            is BdbakEncodeHeadResult.Invalid -> return BdbakStreamWriteResult.Invalid(encoded.error.toWriteError())
        }
        if (bdbakArchiveSizeOf(head, manifest) > BdbakFormatLimits.MAX_ARCHIVE_BYTES) {
            return BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.ARCHIVE_TOO_LARGE)
        }

        val usedNonces = mutableSetOf<List<Byte>>()
        BdbakArchiveCipher.derive(password, salt, kdfParams).use { cipher ->
            val writer = BdbakArchiveStreamWriter(output)
            writer.writeHead(head, plan.size)
            plan.forEachIndexed { index, entry ->
                val plainBytes = readPlaintext(entry)
                    ?: return BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.SOURCE_UNAVAILABLE)
                try {
                    if (plainBytes.size.toLong() != entry.byteSize) {
                        return BdbakStreamWriteResult.Invalid(BdbakStreamWriteError.SIZE_MISMATCH)
                    }
                    val nonce = uniqueNonce(usedNonces)
                    writer.writeEntry(
                        ref = entry.ref,
                        nonce = nonce,
                        cipherText = cipher.encrypt(
                            nonce = nonce,
                            aad = bdbakAadFor(
                                formatVersion = header.formatVersion,
                                headerAad = head.headerBytes,
                                manifestAad = head.manifestBytes,
                                entry = manifest.entries[index]
                            ),
                            plainBytes = plainBytes
                        )
                    )
                } finally {
                    plainBytes.fill(0)
                }
            }
            output.flush()
        }
        return BdbakStreamWriteResult.Success(written = plan.size)
    }

    private fun uniqueNonce(used: MutableSet<List<Byte>>): ByteArray {
        while (true) {
            val nonce = randomBytes(BDBAK_ENTRY_NONCE_BYTES)
            if (used.add(nonce.toList())) return nonce
        }
    }

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also(random::nextBytes)

    private fun BdbakFormatError.toWriteError(): BdbakStreamWriteError =
        when (this) {
            BdbakFormatError.TOO_MANY_ENTRIES -> BdbakStreamWriteError.TOO_MANY_ENTRIES
            BdbakFormatError.ENTRY_TOO_LARGE -> BdbakStreamWriteError.ENTRY_TOO_LARGE
            BdbakFormatError.ARCHIVE_TOO_LARGE,
            BdbakFormatError.MANIFEST_TOO_LARGE -> BdbakStreamWriteError.ARCHIVE_TOO_LARGE
            else -> BdbakStreamWriteError.INVALID_ARCHIVE
        }
}

internal sealed interface BdbakStreamWriteResult {
    data class Success(val written: Int) : BdbakStreamWriteResult
    data class Invalid(val error: BdbakStreamWriteError) : BdbakStreamWriteResult
}

internal enum class BdbakStreamWriteError {
    EMPTY,
    TOO_MANY_ENTRIES,
    ENTRY_TOO_LARGE,
    ARCHIVE_TOO_LARGE,
    SOURCE_UNAVAILABLE,
    SIZE_MISMATCH,
    INVALID_ARCHIVE
}
