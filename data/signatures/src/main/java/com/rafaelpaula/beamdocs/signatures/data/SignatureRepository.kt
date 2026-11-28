package com.rafaelpaula.beamdocs.signatures.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.renderPageBitmap
import com.rafaelpaula.beamdocs.core.file.usePage
import com.rafaelpaula.beamdocs.core.file.usePdfRenderer
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRestoreResult
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SignatureRepository internal constructor(
    private val context: Context,
    private val drawnSignatureRenderer: DrawnSignatureRenderer,
    private val cipher: DocumentEnvelopeCipher,
    private val privacyLogger: PrivacyLogger,
    private val files: SignatureFileWriter,
    private val dispatchers: CoroutineDispatchers,
    /** Writes [Bitmap] as PNG into the stream; `false` means it could not. A seam for tests. */
    private val compressPng: (Bitmap, OutputStream) -> Boolean = ::compressLosslessPng
) : SavedSignatureRepository {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        drawnSignatureRenderer: DrawnSignatureRenderer,
        cipher: DocumentEnvelopeCipher,
        privacyLogger: PrivacyLogger,
        dispatchers: CoroutineDispatchers
    ) : this(context, drawnSignatureRenderer, cipher, privacyLogger, SignatureFileWriter(), dispatchers)

    private val signatureTrigger = MutableStateFlow(0)

    override val savedSignatureFlow: Flow<SignatureItem?> = signatureTrigger
        .map { getDefaultSignature() }
        .flowOn(dispatchers.io)

    private fun refreshSignature() {
        signatureTrigger.value += 1
    }

    private val signaturesDir: File
        get() = File(context.filesDir, "signatures").also { it.mkdirs() }

    // Encrypted-at-rest (S6). The legacy plaintext file is migrated on first read.
    private val defaultSignatureFile: File
        get() = File(signaturesDir, "default_signature.enc")

    private val legacyPlainDefaultFile: File
        get() = File(signaturesDir, "default_signature.png")

    override suspend fun getDefaultSignature(): SignatureItem? = withContext(dispatchers.io) {
        migrateLegacyDefaultIfNeeded()
        defaultSignatureFile
            .takeIf { it.exists() }
            ?.let(::signatureItemFor)
    }

    /**
     * Decrypts in memory (BK2c): the PNG never reaches a plaintext cache file. A returned array is
     * intact and the caller's; one dropped at the `withContext` exit because the caller was
     * cancelled is zeroed by [producedOn], and the cancellation propagates.
     */
    override suspend fun loadSignatureBytes(ref: String): ByteArray? = producedOn(dispatchers.io, discard = { it?.fill(0) }) {
        val artifact = File(ref)
        if (!artifact.exists()) return@producedOn null
        try {
            cipher.decryptBytes(artifact)
        } catch (_: Throwable) {
            currentCoroutineContext().ensureActive()
            privacyLogger.error(SafeErrorCode.of("signature_decrypt_failed"))
            null
        }
    }

    /**
     * Checks both forms under the writer lock, before and without migrating: a legacy plaintext
     * file counts as a local signature even when its migration would fail. Only with neither
     * present is [png] encrypted from memory into place, with the same replacement guarantee as
     * [saveAsDefault]. Cancellation propagates while waiting for the lock, before any write.
     */
    override suspend fun restoreDefaultIfAbsent(png: ByteArray): SavedSignatureRestoreResult = withContext(dispatchers.io) {
        try {
            val result = files.locked {
                if (defaultSignatureFile.exists() || legacyPlainDefaultFile.exists()) {
                    SavedSignatureRestoreResult.KEPT_LOCAL
                } else {
                    replace(defaultSignatureFile) { staging -> cipher.encryptBytes(png, staging) }
                    SavedSignatureRestoreResult.RESTORED
                }
            }
            privacyLogger.debug(SafeErrorCode.of("signature_restore_${result.name.lowercase()}"))
            if (result == SavedSignatureRestoreResult.RESTORED) refreshSignature()
            result
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            privacyLogger.error(SafeErrorCode.of("signature_restore_failed"))
            SavedSignatureRestoreResult.FAILED
        }
    }

    private val transientDir: File
        get() = File(context.cacheDir, "signatures-transient").also { it.mkdirs() }

    private val transientSignatureFile: File
        get() = File(transientDir, "transient_signature.enc")

    /**
     * Replaces the default only once the new signature is completely written, so a failed render,
     * encryption or move keeps the previous default. Cancellation propagates; it can only land
     * while waiting for [files], before anything is written.
     */
    override suspend fun saveAsDefault(source: SignatureSource): SignatureItem? = withContext(dispatchers.io) {
        val startMs = SystemClock.elapsedRealtime()
        try {
            val saved = files.locked {
                val bitmap = renderFinalBitmap(source) ?: return@locked false
                replace(defaultSignatureFile) { staging -> writePng(bitmap, staging) }
                true
            }
            if (!saved) return@withContext null
            privacyLogger.debug(
                SafeErrorCode.of(source.savedMarker),
                PrivacyMetadata.of(
                    "duration_ms" to PrivacySafeString.count(SystemClock.elapsedRealtime() - startMs)
                )
            )
            refreshSignature()
            signatureItemFor(defaultSignatureFile)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            privacyLogger.error(SafeErrorCode.of(source.importFailedMarker))
            null
        }
    }

    override suspend fun prepareTransient(source: SignatureSource): SignatureItem? = withContext(dispatchers.io) {
        try {
            val prepared = files.locked {
                val bitmap = renderFinalBitmap(source) ?: return@locked false
                // A single, replaced file — a session's transient never accumulates.
                // Deliberately does NOT touch defaultSignatureFile or refreshSignature.
                replace(transientSignatureFile) { staging -> writePng(bitmap, staging) }
                true
            }
            if (!prepared) return@withContext null
            privacyLogger.debug(SafeErrorCode.of("signature_transient_prepared"))
            signatureItemFor(transientSignatureFile)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            privacyLogger.error(SafeErrorCode.of(source.importFailedMarker))
            null
        }
    }

    /** Same replacement guarantee as [saveAsDefault]: a failed promote keeps the previous default. */
    override suspend fun promoteToDefault(transient: SignatureItem): SignatureItem? = withContext(dispatchers.io) {
        try {
            val promoted = files.locked {
                val transientFile = File(transient.ref)
                if (!transientFile.isFile) return@locked false
                // Both are already encrypted with the same envelope — a byte copy is enough.
                replace(defaultSignatureFile) { staging -> transientFile.copyTo(staging, overwrite = true) }
                true
            }
            if (!promoted) return@withContext null
            privacyLogger.debug(SafeErrorCode.of("signature_promoted_to_default"))
            refreshSignature()
            signatureItemFor(defaultSignatureFile)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            privacyLogger.error(SafeErrorCode.of("signature_promote_failed"))
            null
        }
    }

    override suspend fun deleteDefaultSignature() = withContext(dispatchers.io) {
        val deleted = files.locked {
            defaultSignatureFile.exists().also { exists ->
                if (exists) secureDelete(defaultSignatureFile)
            }
        }
        if (deleted) refreshSignature()
    }

    override suspend fun clearTransient() {
        withContext(dispatchers.io) {
            files.locked { secureDelete(transientSignatureFile) }
        }
    }

    /**
     * Produces the final, storage-ready bitmap for [source]. Scans and photos go
     * through [cleanSignature] (threshold, background removal, margin trim); a drawn
     * signature is rendered from vectors and already has alpha and tight bounds, so it
     * deliberately bypasses that pipeline.
     */
    private fun renderFinalBitmap(source: SignatureSource): Bitmap? = when (source) {
        is SignatureSource.Image -> decodeSignatureBitmap(source.uri)?.let(::cleanAndRecycle)
        is SignatureSource.Pdf -> decodePdfFirstPage(source.uri)?.let(::cleanAndRecycle)
        is SignatureSource.Drawn -> drawnSignatureRenderer.render(source.signature)
    }

    private fun cleanAndRecycle(source: Bitmap): Bitmap {
        val cleaned = cleanSignature(source)
        if (cleaned !== source) source.recycle()
        return cleaned
    }

    private fun decodePdfFirstPage(uri: OperationalUri): Bitmap? {
        val pfd = context.contentResolver.openFileDescriptor(uri.unwrapForOperation(), "r") ?: return null
        return pfd.use {
            PdfRenderer(it).usePdfRenderer { renderer ->
                if (renderer.pageCount == 0) return null
                renderer.openPage(0).usePage { page ->
                    page.renderPageBitmap(PDF_FIRST_PAGE_WIDTH_PX)
                }
            }
        }
    }

    /**
     * Compresses [bitmap] to PNG straight into the encrypting stream of [targetFile] (S6, SEC2e3):
     * the PNG never exists as a plaintext file. A failed compression throws, so the enclosing
     * [SignatureFileScope.replace] keeps the previous signature.
     */
    private fun writePng(bitmap: Bitmap, targetFile: File) {
        try {
            cipher.encryptStreaming(targetFile) { out ->
                check(compressPng(bitmap, out)) { "signature_png_compress_failed" }
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun signatureItemFor(file: File): SignatureItem =
        SignatureItem(ref = file.absolutePath, createdAt = file.lastModified())

    /** Overwrites the file's bytes with zeros before deleting, so no readable image lingers. */
    private fun secureDelete(file: File) {
        if (!file.exists()) return
        runCatching {
            val length = file.length()
            if (length > 0) {
                FileOutputStream(file).use { out ->
                    val zeros = ByteArray(DEFAULT_WIPE_CHUNK)
                    var remaining = length
                    while (remaining > 0) {
                        val chunk = minOf(remaining, zeros.size.toLong()).toInt()
                        out.write(zeros, 0, chunk)
                        remaining -= chunk
                    }
                    out.flush()
                }
            }
        }
        file.delete()
    }

    /** One-time, idempotent: encrypt a pre-S6 plaintext default signature, then wipe it. */
    private suspend fun migrateLegacyDefaultIfNeeded() {
        if (!legacyPlainDefaultFile.exists()) return
        try {
            val migrated = files.locked {
                // Re-checked under the lock: a concurrent reader may have migrated it already.
                val legacy = legacyPlainDefaultFile
                if (!legacy.exists()) return@locked false
                replace(defaultSignatureFile) { staging -> cipher.encrypt(legacy, staging) }
                secureDelete(legacy)
                true
            }
            if (migrated) privacyLogger.debug(SafeErrorCode.of("signature_migrated_to_encrypted"))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            privacyLogger.error(SafeErrorCode.of("signature_migration_failed"))
        }
    }

    private val SignatureSource.savedMarker: String
        get() = when (this) {
            is SignatureSource.Image -> "signature_saved_from_image"
            is SignatureSource.Pdf -> "signature_saved_from_pdf"
            is SignatureSource.Drawn -> "signature_saved_from_drawing"
        }

    private val SignatureSource.importFailedMarker: String
        get() = when (this) {
            is SignatureSource.Image -> "signature_image_import_failed"
            is SignatureSource.Pdf -> "signature_pdf_import_failed"
            is SignatureSource.Drawn -> "signature_drawing_render_failed"
        }

    private fun decodeSignatureBitmap(uri: OperationalUri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri.unwrapForOperation())?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }

        val sampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, maxSize = 1800)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val bitmap = context.contentResolver.openInputStream(uri.unwrapForOperation())?.use { input ->
            BitmapFactory.decodeStream(input, null, options)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri.unwrapForOperation())?.use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        return rotateForExif(bitmap, orientation)
    }

    private fun calculateSampleSize(width: Int, height: Int, maxSize: Int): Int {
        var sampleSize = 1
        var sampledWidth = width
        var sampledHeight = height
        while (sampledWidth > maxSize || sampledHeight > maxSize) {
            sampleSize *= 2
            sampledWidth /= 2
            sampledHeight /= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    private fun rotateForExif(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            bitmap.recycle()
        }
    }

    private fun cleanSignature(source: Bitmap): Bitmap {
        val backgroundBrightness = estimateBackgroundBrightness(source)
        val trimmed = trimLightMargins(source, backgroundBrightness)
        val trimmedBackground = estimateBackgroundBrightness(trimmed)
        val inkThreshold = (trimmedBackground - 76).coerceIn(80, 175)
        val width = trimmed.width
        val height = trimmed.height
        // One bulk read + one bulk write instead of width*height getPixel/setPixel
        // JNI calls. The per-pixel maths below is byte-for-byte the same as before.
        val pixels = IntArray(width * height)
        trimmed.getPixels(pixels, 0, width, 0, 0, width, height)
        for (i in pixels.indices) {
            val color = pixels[i]
            val red = Color.red(color)
            val green = Color.green(color)
            val blue = Color.blue(color)
            val brightness = (red + green + blue) / 3
            val inkStrength = (inkThreshold - brightness).coerceAtLeast(0)
            val alpha = when {
                brightness >= inkThreshold -> 0
                inkStrength < 22 -> (inkStrength * 5).coerceIn(0, 110)
                inkStrength < 58 -> (110 + (inkStrength - 22) * 4).coerceIn(110, 255)
                else -> 255
            }
            pixels[i] = signatureInkColor(color, alpha)
        }
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        if (trimmed !== source) trimmed.recycle()
        return output
    }

    private fun signatureInkColor(sourceColor: Int, alpha: Int): Int {
        if (alpha == 0) return Color.TRANSPARENT

        val hsv = FloatArray(3)
        Color.colorToHSV(sourceColor, hsv)
        val isColoredInk = hsv[1] > 0.16f

        return if (isColoredInk) {
            hsv[1] = hsv[1].coerceAtLeast(0.55f)
            hsv[2] = hsv[2].coerceIn(0.42f, 0.72f)
            Color.HSVToColor(alpha, hsv)
        } else {
            Color.argb(alpha, 20, 20, 20)
        }
    }

    private fun trimLightMargins(source: Bitmap, backgroundBrightness: Int): Bitmap {
        var left = source.width
        var top = source.height
        var right = -1
        var bottom = -1
        val inkThreshold = (backgroundBrightness - 76).coerceIn(80, 175)

        // Bulk read; the bounding-box scan below visits pixels in the same order
        // (row-major) and computes the same brightness test as the per-pixel version.
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        var index = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val color = pixels[index++]
                val brightness = (Color.red(color) + Color.green(color) + Color.blue(color)) / 3
                if (brightness < inkThreshold) {
                    left = minOf(left, x)
                    top = minOf(top, y)
                    right = maxOf(right, x)
                    bottom = maxOf(bottom, y)
                }
            }
        }

        if (right < left || bottom < top) return source

        val padding = 28
        val crop = Rect(
            (left - padding).coerceAtLeast(0),
            (top - padding).coerceAtLeast(0),
            (right + padding).coerceAtMost(source.width - 1),
            (bottom + padding).coerceAtMost(source.height - 1)
        )
        return Bitmap.createBitmap(source, crop.left, crop.top, crop.width().coerceAtLeast(1), crop.height().coerceAtLeast(1))
    }

    private fun estimateBackgroundBrightness(bitmap: Bitmap): Int {
        val samples = mutableListOf<Int>()
        val stepX = (bitmap.width / 80).coerceAtLeast(1)
        val stepY = (bitmap.height / 80).coerceAtLeast(1)

        for (y in 0 until bitmap.height step stepY) {
            for (x in 0 until bitmap.width step stepX) {
                val color = bitmap.getPixel(x, y)
                samples += (Color.red(color) + Color.green(color) + Color.blue(color)) / 3
            }
        }

        if (samples.isEmpty()) return 245
        samples.sort()
        val index = (samples.lastIndex * 0.92f).toInt().coerceIn(0, samples.lastIndex)
        return samples[index].coerceIn(160, 255)
    }

    private companion object {
        const val PDF_FIRST_PAGE_WIDTH_PX = 1200
        const val DEFAULT_WIPE_CHUNK = 64 * 1024
    }
}

private fun compressLosslessPng(bitmap: Bitmap, out: OutputStream): Boolean =
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
