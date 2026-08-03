package com.rafaelpaula.beamdocs.core.platform.signatures

import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.flow.Flow

interface SavedSignatureRepository {
    val savedSignatureFlow: Flow<SignatureItem?>

    suspend fun getDefaultSignature(): SignatureItem?

    /**
     * Decrypts the signature referenced by [ref] into raw PNG bytes, in memory. The only
     * way to read a stored signature — the on-disk artifact is encrypted (S6). Returns
     * null if the ref is unknown or can't be decoded.
     */
    suspend fun loadSignatureBytes(ref: String): ByteArray?

    /** Persists [source] as the reusable default signature (explicit intent). */
    suspend fun saveAsDefault(source: SignatureSource): SignatureItem?

    /**
     * Writes [source] to a throwaway cache file for a single signing session.
     * Never touches the saved default — this is what the signing screen uses so a
     * one-off scan/photo can't silently overwrite the user's stored signature.
     */
    suspend fun prepareTransient(source: SignatureSource): SignatureItem?

    /** Copies a transient signature over the default, on explicit user request. */
    suspend fun promoteToDefault(transient: SignatureItem): SignatureItem?

    suspend fun deleteDefaultSignature()

    /** Removes any leftover transient signature file. */
    suspend fun clearTransient()
}
