package com.rafaelpaula.beamdocs.core.platform.signatures

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.flow.Flow

interface SavedSignatureRepository {
    val savedSignatureFlow: Flow<SignatureItem?>

    suspend fun getDefaultSignature(): SignatureItem?

    suspend fun saveSignatureFromImage(uri: OperationalUri): SignatureItem?

    suspend fun saveSignatureFromPdf(uri: OperationalUri): SignatureItem?

    suspend fun deleteDefaultSignature()
}
