package com.rafaelpaula.beamdocs.core.file

import java.io.InputStream
import java.io.OutputStream
import javax.crypto.Cipher

/**
 * Reads an authenticated envelope without CipherInputStream's 512-byte output-buffer growth.
 * Android's GCM provider buffers the message until authentication; getOutputSize therefore
 * grows even when update emits nothing. Geometric reuse avoids quadratic allocation churn.
 * The caller owns the private output and must not publish it until this function succeeds.
 */
internal fun readDocumentCipher(input: InputStream, output: OutputStream, cipher: Cipher) {
    val inputBuffer = ByteArray(256 * 1024)
    var outputBuffer = ByteArray(inputBuffer.size)
    fun reserve(inputSize: Int) {
        val required = cipher.getOutputSize(inputSize)
        if (required <= outputBuffer.size) return
        val capacity = maxOf(required.toLong(), outputBuffer.size.toLong() * 2)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val replacement = ByteArray(capacity)
        outputBuffer.fill(0)
        outputBuffer = replacement
    }
    try {
        while (true) {
            val count = input.read(inputBuffer)
            if (count == -1) break
            if (count == 0) continue
            reserve(count)
            val written = cipher.update(inputBuffer, 0, count, outputBuffer, 0)
            output.write(outputBuffer, 0, written)
            outputBuffer.fill(0, 0, written)
        }
        reserve(0)
        // Explicit doFinal propagates authentication failure on every provider.
        val written = cipher.doFinal(outputBuffer, 0)
        output.write(outputBuffer, 0, written)
    } finally {
        inputBuffer.fill(0)
        outputBuffer.fill(0)
    }
}
