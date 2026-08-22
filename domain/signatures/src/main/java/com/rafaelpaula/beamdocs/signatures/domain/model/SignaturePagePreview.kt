package com.rafaelpaula.beamdocs.signatures.domain.model

data class SignaturePagePreview(
    val pngBytes: ByteArray
) {
    val sizeBytes: Int
        get() = pngBytes.size
}
