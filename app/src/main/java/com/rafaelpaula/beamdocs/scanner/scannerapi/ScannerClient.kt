package com.rafaelpaula.beamdocs.scanner.scannerapi

import android.app.Activity
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wrapper around ML Kit Document Scanner.
 *
 * Usage:
 * 1. Call [startScan] with an Activity and the launcher registered via
 *    [rememberLauncherForActivityResult] in Compose (use [GmsDocumentScanningResult.Companion.getFromActivityResult]).
 * 2. The result (PDF URI + page count) is delivered through the launcher callback in the ViewModel.
 */
@Singleton
class ScannerClient @Inject constructor() {

    private val options = GmsDocumentScannerOptions.Builder()
        .setGalleryImportAllowed(false)
        .setPageLimit(1)           // MVP: single-page scan
        .setResultFormats(
            GmsDocumentScannerOptions.RESULT_FORMAT_PDF
        )
        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        .build()

    /**
     * Launch the ML Kit document scanner flow.
     * [launcher] must be created with [rememberLauncherForActivityResult] using
     * [ActivityResultContracts.StartIntentSenderForResult].
     */
    fun startScan(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                launcher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { e ->
                Timber.e(e, "ScannerClient: failed to get scan intent")
            }
    }

    /**
     * Parse the raw ActivityResult into a [ScanResult].
     * Call this inside the launcher callback.
     */
    fun parseResult(
        resultCode: Int,
        data: android.content.Intent?
    ): kotlin.Result<ScanSuccess> {
        if (resultCode != Activity.RESULT_OK) {
            return kotlin.Result.failure(ScanCancelledException())
        }
        return try {
            val result = GmsDocumentScanningResult.fromActivityResultIntent(data)
            val pdf = result?.pdf
            if (pdf != null) {
                kotlin.Result.success(ScanSuccess(pdfUri = pdf.uri, pageCount = pdf.pageCount))
            } else {
                kotlin.Result.failure(Exception("No PDF in scan result"))
            }
        } catch (e: Exception) {
            kotlin.Result.failure(e)
        }
    }

    data class ScanSuccess(val pdfUri: Uri, val pageCount: Int)
    class ScanCancelledException : Exception("Scan was cancelled by user")
}
