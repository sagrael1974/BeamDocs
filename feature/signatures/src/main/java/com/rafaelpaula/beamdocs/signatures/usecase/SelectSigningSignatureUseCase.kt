package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.image.PngBitmapDecoder
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import javax.inject.Inject

class SelectSigningSignatureUseCase @Inject constructor(
    private val signatureRepository: SavedSignatureRepository
) {
    suspend operator fun invoke(request: SelectSigningSignatureRequest): SelectSigningSignatureResult {
        // A freshly scanned/picked signature is prepared as a *transient* — it never
        // overwrites the saved default. Only "use saved" reads the stored default.
        val signature = when (request) {
            is SelectSigningSignatureRequest.Image ->
                signatureRepository.prepareTransient(SignatureSource.Image(request.uri))
            is SelectSigningSignatureRequest.Pdf ->
                signatureRepository.prepareTransient(SignatureSource.Pdf(request.uri))
            is SelectSigningSignatureRequest.Drawn ->
                signatureRepository.prepareTransient(SignatureSource.Drawn(request.signature))
            SelectSigningSignatureRequest.Saved ->
                signatureRepository.getDefaultSignature()
        } ?: return SelectSigningSignatureResult.Missing

        val preview = signature.decodePreview() ?: return SelectSigningSignatureResult.Missing
        return SelectSigningSignatureResult.Selected(
            signature = signature,
            preview = preview,
            isTransient = request !is SelectSigningSignatureRequest.Saved
        )
    }

    private suspend fun SignatureItem.decodePreview(): Bitmap? {
        val bytes = signatureRepository.loadSignatureBytes(ref) ?: return null
        return PngBitmapDecoder.decode(bytes)
    }
}

sealed interface SelectSigningSignatureRequest {
    data class Image(val uri: OperationalUri) : SelectSigningSignatureRequest
    data class Pdf(val uri: OperationalUri) : SelectSigningSignatureRequest
    data class Drawn(val signature: DrawnSignature) : SelectSigningSignatureRequest
    data object Saved : SelectSigningSignatureRequest
}

sealed interface SelectSigningSignatureResult {
    data object Missing : SelectSigningSignatureResult
    data class Selected(
        val signature: SignatureItem,
        val preview: Bitmap?,
        val isTransient: Boolean
    ) : SelectSigningSignatureResult
}
