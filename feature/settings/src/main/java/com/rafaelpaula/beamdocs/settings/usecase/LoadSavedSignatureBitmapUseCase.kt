package com.rafaelpaula.beamdocs.settings.usecase

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import javax.inject.Inject

/**
 * Decodes the saved signature for the settings preview. The signature is encrypted
 * at rest, so the bytes come from the repository (never Coil on a path, which would
 * leave a decrypted copy in the disk cache). Bitmap decoding lives here rather than
 * in the ViewModel so the feature keeps platform boundaries behind a use case.
 */
class LoadSavedSignatureBitmapUseCase @Inject constructor(
    private val signatureRepository: SavedSignatureRepository
) {
    suspend operator fun invoke(item: SignatureItem?): Bitmap? {
        val bytes = item?.ref?.let { signatureRepository.loadSignatureBytes(it) } ?: return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }
}
