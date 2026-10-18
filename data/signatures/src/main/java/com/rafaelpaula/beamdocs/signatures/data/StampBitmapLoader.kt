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
    private val signatureRepository: SavedSignatureRepository,
    private val textStampRenderer: TextStampRenderer
) {
    /**
     * [inMemorySignatures] answers a signature ref with bytes the caller already holds — the snapshot
     * a revision owns — before the saved-signature repository is asked.
     */
    suspend fun resolve(
        stamps: List<PlacedStamp>,
        inMemorySignatures: Map<String, ByteArray> = emptyMap()
    ): StampResolution {
        val sources = stamps.map { stamp ->
            when (val content = stamp.content) {
                is StampContent.Signature -> signatureSource(content.ref, stamp, inMemorySignatures[content.ref])
                    ?: return StampResolution.Failed(SignedPdfOutcome.SignatureMissing)
                // Rendered again at draw time from the text alone, like a signature decoded from its bytes.
                is StampContent.Text -> StampSource(stamp.placement) { textStampRenderer.render(content.text) }
            }
        }
        return StampResolution.Ready(sources)
    }

    /**
     * The signature is encrypted at rest — decrypted to bytes in memory, never a plaintext file.
     * The bytes are checked to decode here; each draw decodes its own bitmap from them.
     */
    private suspend fun signatureSource(ref: String, stamp: PlacedStamp, held: ByteArray?): StampSource? {
        val bytes = held ?: signatureRepository.loadSignatureBytes(ref) ?: return null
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
