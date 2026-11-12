package com.rafaelpaula.beamdocs.backup.data

import android.graphics.ImageDecoder
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreSignatureOutcome
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRestoreResult
import java.nio.ByteBuffer
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * DQ10 group C (BK2c): the saved reusable signature, archived only on a per-backup opt-in.
 *
 * It travels as PNG bytes in the encrypted workspace entry, never as an entry of its own: an entry
 * would show its presence and size in the plaintext manifest. The bytes never reach `toString()`.
 */
internal class BdbakSavedSignaturePng(bytes: ByteArray) {
    private val data = bytes

    /** The bytes themselves, not a copy: callers that keep them past the call wipe them through [wipe]. */
    val bytes: ByteArray get() = data

    fun wipe() = data.fill(0)

    override fun equals(other: Any?): Boolean = other is BdbakSavedSignaturePng && other.data.contentEquals(data)

    override fun hashCode(): Int = data.contentHashCode()

    override fun toString(): String = "BdbakSavedSignaturePng(redacted)"
}

/**
 * The checks that need no image decoder: size within the shared cap, the PNG signature, an `IHDR`
 * first chunk and both sides within [BdbakFormatLimits.MAX_SAVED_SIGNATURE_SIDE_PX]. Export and
 * restore both run it, so restore accepts exactly what export can write.
 */
internal object BdbakSavedSignatureShape {
    private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private const val IHDR_LENGTH = 13
    private const val HEADER_BYTES = 8 + 4 + 4 + IHDR_LENGTH + 4

    fun accepts(png: ByteArray): Boolean {
        if (png.size < HEADER_BYTES || png.size > BdbakFormatLimits.MAX_SAVED_SIGNATURE_BYTES) return false
        if (!png.copyOfRange(0, PNG_SIGNATURE.size).contentEquals(PNG_SIGNATURE)) return false
        if (png.intAt(8) != IHDR_LENGTH) return false
        if (png.copyOfRange(12, 16).decodeToString() != "IHDR") return false
        val maxSide = BdbakFormatLimits.MAX_SAVED_SIGNATURE_SIDE_PX
        return png.intAt(16) in 1..maxSide && png.intAt(20) in 1..maxSide
    }

    private fun ByteArray.intAt(offset: Int): Int =
        (this[offset].toInt() and 0xFF shl 24) or
            (this[offset + 1].toInt() and 0xFF shl 16) or
            (this[offset + 2].toInt() and 0xFF shl 8) or
            (this[offset + 3].toInt() and 0xFF)
}

/**
 * Proves that PNG bytes decode as a whole image. Behind an interface so JVM tests use a fake; the
 * real decoder ([AndroidSavedSignatureImageDecoder]) is proven on a device.
 */
fun interface SavedSignatureImageDecoder {
    fun decodes(png: ByteArray): Boolean
}

/**
 * Decodes with [ImageDecoder], which refuses an incomplete or damaged image when its partial-image
 * listener returns `false`. `BitmapFactory` cannot be used for this: it returns a partly filled
 * bitmap for input that breaks off after a valid header. The image is sampled down while decoding,
 * so every row is still inflated but the bitmap stays small.
 */
class AndroidSavedSignatureImageDecoder @Inject constructor() : SavedSignatureImageDecoder {
    override fun decodes(png: ByteArray): Boolean = try {
        var isPng = false
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(png))) { decoder, info, _ ->
            isPng = info.mimeType == PNG_MIME_TYPE
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(sampleSizeFor(maxOf(info.size.width, info.size.height)))
            decoder.setOnPartialImageListener { false }
        }
        bitmap.recycle()
        isPng
    } catch (_: Exception) {
        false
    } catch (_: OutOfMemoryError) {
        false
    }

    private fun sampleSizeFor(longestSide: Int): Int {
        var sample = 1
        while (longestSide / sample > CHECK_SIDE_PX) sample *= 2
        return sample
    }

    private companion object {
        const val PNG_MIME_TYPE = "image/png"
        const val CHECK_SIDE_PX = 512
    }
}

/**
 * The backup's one door to the saved signature, for export and restore. Reading for an archive and
 * the restore write both go through [SavedSignatureRepository]; the decoder proves the bytes.
 */
class BdbakSavedSignatureAccess @Inject constructor(
    private val repository: SavedSignatureRepository,
    internal val decoder: SavedSignatureImageDecoder
) {
    /**
     * The saved signature as validated PNG bytes, or `null` when it cannot be included: none is
     * saved, it cannot be read, or it fails the checks restore applies. The caller reports `null`
     * as a skipped signature.
     */
    internal suspend fun readForArchive(): BdbakSavedSignaturePng? {
        val png = try {
            val item = repository.getDefaultSignature() ?: return null
            BdbakSavedSignaturePng(repository.loadSignatureBytes(item.ref) ?: return null)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return null
        }
        if (BdbakSavedSignatureShape.accepts(png.bytes) && decoder.decodes(png.bytes)) return png
        png.wipe()
        return null
    }

    /** Runs only after a committed restore; a signature already on this device always wins. */
    internal suspend fun restore(png: BdbakSavedSignaturePng): EncryptedRestoreSignatureOutcome =
        when (repository.restoreDefaultIfAbsent(png.bytes)) {
            SavedSignatureRestoreResult.RESTORED -> EncryptedRestoreSignatureOutcome.RESTORED
            SavedSignatureRestoreResult.KEPT_LOCAL -> EncryptedRestoreSignatureOutcome.KEPT_LOCAL
            SavedSignatureRestoreResult.FAILED -> EncryptedRestoreSignatureOutcome.FAILED
        }
}
