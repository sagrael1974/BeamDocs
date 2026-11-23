package com.rafaelpaula.beamdocs.core.file

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/** On-disk envelope format of a secured document artifact. */
enum class DocumentEnvelopeFormat { V1, V2, PLAINTEXT, UNKNOWN }

/**
 * Encrypts/decrypts secured document artifacts (PDFs, thumbnails, OCR text) on disk.
 *
 * Two on-disk formats coexist:
 *
 * **v1 (`BDPDF1`, legacy)** — the whole file is encrypted directly with the Keystore/StrongBox key:
 * ```
 * [HEADER "BDPDF1" (6B)] [nonce (12B)] [AES-256-GCM(keystoreKey, AAD=HEADER) content+tag]
 * ```
 * StrongBox bulk crypto is ~hundreds of KB/s, so large files are slow to open. See
 * `docs/codex/DOCUMENT_DECRYPTION_ENVELOPE_PLAN.md`.
 *
 * **v2 (`BDPDF2`, envelope)** — a per-document Data Encryption Key (DEK) is wrapped by the Keystore
 * key (one small secure-element operation); the bulk content is encrypted with the DEK in software
 * (hardware-accelerated AES), which is orders of magnitude faster:
 * ```
 * off  field          size   layer
 * 0    HEADER "BDPDF2" 6B     —
 * 6    dekNonce        12B    wrap
 * 18   wrappedDek      48B    wrap  (32B DEK + 16B GCM tag)
 * 66   contentNonce    12B    content
 * 78   contentCipher   var.   content ciphertext + 16B GCM tag
 * ```
 *
 * **AAD binding (v2):** each GCM layer authenticates every format byte that precedes it, so tampering
 * with (or splicing in) any earlier segment fails the GCM tag on that same layer, not one layer later:
 * ```
 * AAD_wrap    = HEADER || dekNonce                                (18B)
 * AAD_content = HEADER || dekNonce || wrappedDek || contentNonce  (78B)
 * ```
 *
 * Read side is dual-format (legacy v1 still decrypts unchanged). Write side emits v2 ([encrypt] ->
 * [encryptV2]); [encryptV1] is retained only so tests can produce legacy fixtures and is never the
 * production writer.
 */
@Singleton
class DocumentEnvelopeCipher @Inject constructor(
    private val keyProvider: DocumentEncryptionKeyProvider
) {
    /** Encrypts [inputFile] into [outputFile] using the v2 envelope format. */
    fun encrypt(inputFile: File, outputFile: File) {
        encryptV2(inputFile, outputFile)
    }

    /** Decrypts [inputFile] into [outputFile], dispatching on the on-disk format (v1 or v2). */
    fun decrypt(inputFile: File, outputFile: File) {
        outputFile.parentFile?.mkdirs()
        try {
            FileOutputStream(outputFile).use { output -> decryptInto(inputFile, output) }
        } catch (failure: Throwable) {
            outputFile.delete()
            throw failure
        }
    }

    /**
     * Encrypts [plaintext] into [outputFile] in the v2 envelope format without ever writing the
     * plaintext to disk. For small secrets only; bulk artifacts stream through [encrypt].
     */
    fun encryptBytes(plaintext: ByteArray, outputFile: File) {
        ByteArrayInputStream(plaintext).use { input -> encryptV2Stream(input, outputFile) }
    }

    /**
     * Encrypts whatever [write] puts into the stream it is handed straight into [outputFile], in the
     * same v2 envelope as [encrypt]. The plaintext only passes through memory, so a producer that
     * streams (a bitmap compressing itself, say) never needs a plaintext file or a buffer of known
     * size. [write] must not keep the stream after it returns.
     *
     * If [write] or the encryption throws once [outputFile] is opened, it is deleted and the
     * failure propagates unchanged, cancellation included: no partial envelope is left behind. A
     * failure before that (the Keystore key, say) leaves whatever was at [outputFile] alone. A
     * failed [write] never finalizes the cipher, so a truncated payload never gets a valid tag.
     */
    fun encryptStreaming(outputFile: File, write: (OutputStream) -> Unit) {
        encryptV2Into(outputFile, deletePartialOnFailure = true, write = write)
    }

    /**
     * Decrypts [inputFile] into memory, the read-side counterpart of [encryptBytes]. The plaintext
     * never reaches the filesystem, so it is bounded by the caller's own payload size.
     *
     * Callers of this wipe the array they get back, which only helps if nothing else still holds
     * the same bytes. A plain [ByteArrayOutputStream] would: it returns a copy and keeps its own
     * buffer, and every time it grows it abandons the previous one unwiped. So the accumulator is
     * sized from the ciphertext -- always larger than the plaintext inside it, header and tag see
     * to that -- which means it never grows, and its single buffer is wiped here.
     */
    fun decryptBytes(inputFile: File): ByteArray {
        val accumulator = WipeableByteArrayOutputStream(presizedAccumulatorFor(inputFile))
        return try {
            decryptInto(inputFile, accumulator)
            accumulator.toByteArray()
        } finally {
            accumulator.wipe()
        }
    }

    /**
     * An envelope is header, nonces, wrapped key, ciphertext and tag, so its length always exceeds
     * the plaintext inside it: sizing the accumulator from the file guarantees it never grows.
     *
     * This is a size hint, not a limit. An unreadable length, or one past the cap, only means the
     * accumulator starts smaller and grows the ordinary way -- the payload still decrypts, and only
     * the wipe guarantee weakens, which is why the cap sits far above any locator.
     */
    private fun presizedAccumulatorFor(inputFile: File): Int {
        val length = runCatching { inputFile.length() }.getOrDefault(0L)
        return length.coerceIn(1L, MAX_PRESIZED_ACCUMULATOR_BYTES.toLong()).toInt()
    }

    private fun decryptInto(inputFile: File, output: OutputStream) {
        FileInputStream(inputFile).use { rawInput ->
            val magic = rawInput.readExact(MAGIC_BYTES)
            when {
                magic.contentEquals(HEADER_V1) -> decryptV1Body(rawInput, output)
                magic.contentEquals(HEADER_V2) -> decryptV2Body(rawInput, output)
                else -> error("unsupported_document_envelope")
            }
        }
    }

    fun isEncrypted(file: File): Boolean =
        when (formatVersion(file)) {
            DocumentEnvelopeFormat.V1, DocumentEnvelopeFormat.V2 -> true
            DocumentEnvelopeFormat.PLAINTEXT, DocumentEnvelopeFormat.UNKNOWN -> false
        }

    /** Reports the on-disk envelope format of [file] from its magic header. */
    fun formatVersion(file: File): DocumentEnvelopeFormat {
        if (!file.exists() || !file.isFile) return DocumentEnvelopeFormat.UNKNOWN
        if (file.length() < MAGIC_BYTES) return DocumentEnvelopeFormat.PLAINTEXT
        return runCatching {
            FileInputStream(file).use { input ->
                val magic = input.readExact(MAGIC_BYTES)
                when {
                    magic.contentEquals(HEADER_V1) -> DocumentEnvelopeFormat.V1
                    magic.contentEquals(HEADER_V2) -> DocumentEnvelopeFormat.V2
                    else -> DocumentEnvelopeFormat.PLAINTEXT
                }
            }
        }.getOrDefault(DocumentEnvelopeFormat.UNKNOWN)
    }

    /**
     * Plaintext length of [file] without decrypting it. Envelope overhead is fixed per format
     * (v1: magic + nonce + tag; v2: additionally the wrapped DEK and its nonce), so this costs a
     * `length()` and a magic check. Returns `null` when the format is unknown or the file is too
     * short to carry its own envelope.
     */
    fun plaintextLengthOf(file: File): Long? {
        if (!file.exists() || !file.isFile) return null
        val overheadBytes = when (formatVersion(file)) {
            DocumentEnvelopeFormat.V1 -> V1_OVERHEAD_BYTES
            DocumentEnvelopeFormat.V2 -> V2_OVERHEAD_BYTES
            DocumentEnvelopeFormat.PLAINTEXT -> 0L
            DocumentEnvelopeFormat.UNKNOWN -> return null
        }
        return (file.length() - overheadBytes).takeIf { it >= 0L }
    }

    // --- v1 (legacy) ---------------------------------------------------------

    /** Writes v1 format. Retained for test fixtures only; production writes v2 via [encrypt]. */
    internal fun encryptV1(inputFile: File, outputFile: File) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, keyProvider.getOrCreateKey())
            updateAAD(HEADER_V1)
        }
        val nonce = requireNotNull(cipher.iv) { "missing_document_envelope_nonce" }
        require(nonce.size == NONCE_BYTES) { "invalid_document_envelope_nonce" }
        outputFile.parentFile?.mkdirs()
        FileInputStream(inputFile).use { input ->
            FileOutputStream(outputFile).use { rawOutput ->
                rawOutput.write(HEADER_V1)
                rawOutput.write(nonce)
                CipherOutputStream(rawOutput, cipher).use { encryptedOutput ->
                    input.copyTo(encryptedOutput, bufferSize = IO_BUFFER_BYTES)
                }
            }
        }
    }

    private fun decryptV1Body(rawInput: InputStream, output: OutputStream) {
        val nonce = rawInput.readExact(NONCE_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, keyProvider.getOrCreateKey(), GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(HEADER_V1)
        }
        readDocumentCipher(rawInput, output, cipher)
    }

    // --- v2 (envelope) -------------------------------------------------------

    /**
     * Writes [inputFile] into [outputFile] in the v2 envelope format. Not yet the default writer
     * (see class KDoc / envelope plan stage E0). Exposed for unit tests until E1 wires it in.
     */
    internal fun encryptV2(inputFile: File, outputFile: File) {
        FileInputStream(inputFile).use { input -> encryptV2Stream(input, outputFile) }
    }

    private fun encryptV2Stream(input: InputStream, outputFile: File) {
        encryptV2Into(outputFile, deletePartialOnFailure = false) { encryptedOutput ->
            input.copyTo(encryptedOutput, bufferSize = IO_BUFFER_BYTES)
        }
    }

    private fun encryptV2Into(outputFile: File, deletePartialOnFailure: Boolean, write: (OutputStream) -> Unit) {
        val dekBytes = ByteArray(DEK_BYTES).also { SecureRandom().nextBytes(it) }
        try {
            // Wrap the DEK with the Keystore key. AAD_wrap = HEADER || dekNonce.
            val wrapCipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, keyProvider.getOrCreateKey())
            }
            val dekNonce = requireNotNull(wrapCipher.iv) { "missing_dek_nonce" }
            require(dekNonce.size == NONCE_BYTES) { "invalid_dek_nonce" }
            wrapCipher.updateAAD(aadWrap(dekNonce))
            val wrappedDek = wrapCipher.doFinal(dekBytes)
            require(wrappedDek.size == WRAPPED_DEK_BYTES) { "invalid_wrapped_dek_size" }

            // Encrypt the content with the DEK in software. AAD_content = full preceding prefix.
            val contentCipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(dekBytes, AES))
            }
            val contentNonce = requireNotNull(contentCipher.iv) { "missing_content_nonce" }
            require(contentNonce.size == NONCE_BYTES) { "invalid_content_nonce" }
            contentCipher.updateAAD(aadContent(dekNonce, wrappedDek, contentNonce))

            outputFile.parentFile?.mkdirs()
            try {
                FileOutputStream(outputFile).use { rawOutput ->
                    rawOutput.write(HEADER_V2)
                    rawOutput.write(dekNonce)
                    rawOutput.write(wrappedDek)
                    rawOutput.write(contentNonce)
                    // Closed (and so finalized with its tag) only after [write] succeeds.
                    val encryptedOutput = CipherOutputStream(rawOutput, contentCipher)
                    write(encryptedOutput)
                    encryptedOutput.close()
                }
            } catch (failure: Throwable) {
                if (deletePartialOnFailure) outputFile.delete()
                throw failure
            }
        } finally {
            dekBytes.fill(0)
        }
    }

    private fun decryptV2Body(rawInput: InputStream, output: OutputStream) {
        val dekNonce = rawInput.readExact(NONCE_BYTES)
        val wrappedDek = rawInput.readExact(WRAPPED_DEK_BYTES)
        val contentNonce = rawInput.readExact(NONCE_BYTES)

        // Unwrap the DEK. A mismatch in HEADER/dekNonce fails here (AAD_wrap), before any content read.
        val dekBytes = Cipher.getInstance(TRANSFORMATION).run {
            init(Cipher.DECRYPT_MODE, keyProvider.getOrCreateKey(), GCMParameterSpec(TAG_BITS, dekNonce))
            updateAAD(aadWrap(dekNonce))
            doFinal(wrappedDek)
        }
        try {
            require(dekBytes.size == DEK_BYTES) { "invalid_dek_size" }
            val contentCipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(dekBytes, AES), GCMParameterSpec(TAG_BITS, contentNonce))
                updateAAD(aadContent(dekNonce, wrappedDek, contentNonce))
            }
            readDocumentCipher(rawInput, output, contentCipher)
        } finally {
            dekBytes.fill(0)
        }
    }

    private fun aadWrap(dekNonce: ByteArray): ByteArray = HEADER_V2 + dekNonce

    private fun aadContent(dekNonce: ByteArray, wrappedDek: ByteArray, contentNonce: ByteArray): ByteArray =
        HEADER_V2 + dekNonce + wrappedDek + contentNonce

    private fun InputStream.readExact(size: Int): ByteArray {
        val buffer = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val read = read(buffer, offset, size - offset)
            if (read == -1) error("truncated_document_envelope")
            offset += read
        }
        return buffer
    }

    /**
     * A [ByteArrayOutputStream] whose buffer can be wiped. `toByteArray` returns a copy and the
     * original stays readable on the heap until a garbage collection nobody can schedule, so the
     * one array this accumulator owns is zeroed as soon as the caller has its copy.
     */
    private class WipeableByteArrayOutputStream(size: Int) : ByteArrayOutputStream(size) {
        fun wipe() {
            buf.fill(0)
            count = 0
        }
    }

    private companion object {
        val HEADER_V1 = "BDPDF1".toByteArray(Charsets.US_ASCII)
        val HEADER_V2 = "BDPDF2".toByteArray(Charsets.US_ASCII)
        const val MAGIC_BYTES = 6
        const val AES = "AES"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val NONCE_BYTES = 12
        const val TAG_BITS = 128
        const val TAG_BYTES = 16
        const val DEK_BYTES = 32
        const val WRAPPED_DEK_BYTES = DEK_BYTES + TAG_BYTES
        const val IO_BUFFER_BYTES = 256 * 1024

        /** A deletion payload holds one filesystem path; anything near this is already wrong. */
        const val MAX_PRESIZED_ACCUMULATOR_BYTES = 64 * 1024
        const val V1_OVERHEAD_BYTES = (MAGIC_BYTES + NONCE_BYTES + TAG_BYTES).toLong()
        const val V2_OVERHEAD_BYTES =
            (MAGIC_BYTES + NONCE_BYTES + WRAPPED_DEK_BYTES + NONCE_BYTES + TAG_BYTES).toLong()
    }
}
