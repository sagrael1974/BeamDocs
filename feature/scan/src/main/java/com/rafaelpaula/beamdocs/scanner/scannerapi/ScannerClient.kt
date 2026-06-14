package com.rafaelpaula.beamdocs.scanner.scannerapi

import android.app.Activity
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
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
class ScannerClient @Inject constructor(
    private val optionsFactory: ScannerOptionsFactory,
    private val privacyLogger: PrivacyLogger = PrivacyLogger()
) {

    /**
     * Launch the ML Kit document scanner flow.
     * [pageLimit] determines how many pages the scanner should allow in this run.
     */
    fun startScan(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        pageLimit: Int,
        onFailure: (ScannerResult.ScannerUnavailable, Throwable) -> Unit
    ) {
        GmsDocumentScanning.getClient(optionsFactory.build(pageLimit))
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                launcher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { e ->
                privacyLogger.error(SafeErrorCode.of("scanner_start_intent_unavailable"))
                onFailure(ScannerResultMapper.fromStartFailure(), e)
            }
    }

    /**
     * Parse the raw ActivityResult into a [ScannerResult].
     * Call this inside the launcher callback.
     */
    fun parseResult(
        resultCode: Int,
        data: Intent?
    ): ScannerResult {
        return try {
            val result = GmsDocumentScanningResult.fromActivityResultIntent(data)
            val pdf = result?.pdf
            ScannerResultMapper.fromParsedResult(
                resultCode = resultCode,
                pdfUri = pdf?.uri,
                pageCount = pdf?.pageCount
            )
        } catch (e: Exception) {
            privacyLogger.error(SafeErrorCode.of("scanner_parse_result_failed"))
            ScannerResult.ScanFailed
        }
    }
}
