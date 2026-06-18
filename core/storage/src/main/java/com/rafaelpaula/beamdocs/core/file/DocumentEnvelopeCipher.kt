package com.rafaelpaula.beamdocs.core.file

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentEnvelopeCipher @Inject constructor(
    private val keyProvider: DocumentEncryptionKeyProvider
) {
    fun encrypt(inputFile: File, outputFile: File) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, keyProvider.getOrCreateKey())
            updateAAD(HEADER)
        }
        val nonce = requireNotNull(cipher.iv) { "missing_document_envelope_nonce" }
        require(nonce.size == NONCE_BYTES) { "invalid_document_envelope_nonce" }
        outputFile.parentFile?.mkdirs()
        FileInputStream(inputFile).use { input ->
            FileOutputStream(outputFile).use { rawOutput ->
                rawOutput.write(HEADER)
                rawOutput.write(nonce)
                CipherOutputStream(rawOutput, cipher).use { encryptedOutput ->
                    input.copyTo(encryptedOutput, bufferSize = IO_BUFFER_BYTES)
                }
            }
        }
    }

    fun decrypt(inputFile: File, outputFile: File) {
        FileInputStream(inputFile).use { rawInput ->
            val header = rawInput.readExact(HEADER.size)
            require(header.contentEquals(HEADER)) { "unsupported_document_envelope" }
            val nonce = rawInput.readExact(NONCE_BYTES)
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, keyProvider.getOrCreateKey(), GCMParameterSpec(TAG_BITS, nonce))
                updateAAD(HEADER)
            }
            outputFile.parentFile?.mkdirs()
            CipherInputStream(rawInput, cipher).use { decryptedInput ->
                FileOutputStream(outputFile).use { output ->
                    decryptedInput.copyTo(output, bufferSize = IO_BUFFER_BYTES)
                }
            }
        }
    }

    fun isEncrypted(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < HEADER.size + NONCE_BYTES) return false
        return runCatching {
            FileInputStream(file).use { input ->
                input.readExact(HEADER.size).contentEquals(HEADER)
            }
        }.getOrDefault(false)
    }

    private fun FileInputStream.readExact(size: Int): ByteArray {
        val buffer = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val read = read(buffer, offset, size - offset)
            if (read == -1) error("truncated_document_envelope")
            offset += read
        }
        return buffer
    }

    private companion object {
        val HEADER = byteArrayOf('B'.code.toByte(), 'D'.code.toByte(), 'P'.code.toByte(), 'D'.code.toByte(), 'F'.code.toByte(), '1'.code.toByte())
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val NONCE_BYTES = 12
        const val TAG_BITS = 128
        const val IO_BUFFER_BYTES = 256 * 1024
    }
}
