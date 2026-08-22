package com.rafaelpaula.beamdocs.signatures.domain.model

/**
 * A stored signature. [ref] is an opaque handle into the signature store — NOT a plain
 * image path. It points at an encrypted artifact, so callers must decode through the
 * repository (`loadSignatureBytes`), never `BitmapFactory.decodeFile(ref)` (S6).
 */
data class SignatureItem(
    val ref: String,
    val createdAt: Long
)
