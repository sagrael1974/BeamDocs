package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** One recognized line of a rendered page: its text and its box in that bitmap's pixels, if known. */
class RecognizedTextLine(val text: String, val box: Rect?) {
    override fun toString(): String = "RecognizedTextLine(redacted)"
}

/**
 * Recognizes the text lines of a rendered page for signature-field detection, on the device only.
 * Production binds [MlKitSignatureFieldTextRecognizer]; a test can answer with fixed lines.
 */
interface SignatureFieldTextRecognizer {
    /** The lines of [page] in reading order, or `null` when recognition failed. */
    suspend fun recognize(page: Bitmap): List<RecognizedTextLine>?
}

/** On-device ML Kit Latin text recognition; nothing leaves the device and no text is logged. */
class MlKitSignatureFieldTextRecognizer @Inject constructor(
    private val privacyLogger: PrivacyLogger
) : SignatureFieldTextRecognizer {
    override suspend fun recognize(page: Bitmap): List<RecognizedTextLine>? {
        val input = InputImage.fromBitmap(page, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val text = suspendCancellableCoroutine<Text?> { continuation ->
            recognizer.process(input)
                .addOnSuccessListener { continuation.resume(it) }
                .addOnFailureListener {
                    privacyLogger.warn(SafeErrorCode.of("signature_field_ocr_failed"))
                    continuation.resume(null)
                }
        } ?: return null
        return text.textBlocks.flatMap { it.lines }.map { RecognizedTextLine(it.text, it.boundingBox) }
    }
}
