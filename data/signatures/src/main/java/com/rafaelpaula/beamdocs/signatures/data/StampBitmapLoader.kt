package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.BitmapFactory
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import javax.inject.Inject

/**
 * Turns the stamps of a signed copy into [StampSource]s before any output file exists, so a stamp
 * that cannot be drawn refuses the save instead of failing halfway through it.
 */
class StampBitmapLoader @Inject constructor(
    private val signatureRepository: SavedSignatureRepository
) {
    suspend fun resolve(stamps: List<PlacedStamp>): StampResolution {
        val sources = stamps.map { stamp ->
            when (val content = stamp.content) {
                is StampContent.Signature -> signatureSource(content.ref, stamp)
                    ?: return StampResolution.Failed(SignedPdfOutcome.SignatureMissing)
                // No text renderer yet (Fill and Sign Lite Slice 2) and no UI creates one, so a text
                // stamp is refused before anything is written rather than silently dropped.
                is StampContent.Text -> return StampResolution.Failed(SignedPdfOutcome.SaveFailed)
            }
        }
        return StampResolution.Ready(sources)
    }

    /**
     * The signature is encrypted at rest — decrypted to bytes in memory, never a plaintext file.
     * The bytes are checked to decode here; each draw decodes its own bitmap from them.
     */
    private suspend fun signatureSource(ref: String, stamp: PlacedStamp): StampSource? {
        val bytes = signatureRepository.loadSignatureBytes(ref) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        return StampSource(stamp.placement) {
            checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size)) { "signature did not decode" }
        }
    }
}

sealed interface StampResolution {
    data class Ready(val stamps: List<StampSource>) : StampResolution
    data class Failed(val outcome: SignedPdfOutcome) : StampResolution
}
