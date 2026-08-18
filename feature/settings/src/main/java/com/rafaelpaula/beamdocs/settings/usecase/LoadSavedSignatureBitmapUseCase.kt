package com.rafaelpaula.beamdocs.settings.usecase

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Decodes the saved signature for the settings preview. The signature is encrypted
 * at rest, so the bytes come from the repository (never Coil on a path, which would
 * leave a decrypted copy in the disk cache). Bitmap decoding lives here rather than
 * in the ViewModel so the feature keeps platform boundaries behind a use case.
 *
 * Reading and decoding run on the IO dispatcher owned by this use case; callers do not pick one,
 * so no ViewModel has to wrap the call in a dispatcher it does not own.
 */
class LoadSavedSignatureBitmapUseCase @Inject constructor(
    private val signatureRepository: SavedSignatureRepository,
    private val dispatchers: CoroutineDispatchers
) {
    suspend operator fun invoke(item: SignatureItem?): Bitmap? {
        val ref = item?.ref ?: return null
        return withContext(dispatchers.io) {
            val bytes = signatureRepository.loadSignatureBytes(ref) ?: return@withContext null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }
}
