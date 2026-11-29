package com.rafaelpaula.beamdocs.scanner.scannerapi

import android.app.Activity
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult

/**
 * The single owner of the scanner send-failure shape: true only when the launch of the scanner
 * returned but `startIntentSenderForResult` threw, so AndroidX posted `RESULT_CANCELED` with the
 * action [StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST] and the extra
 * [StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION] (AndroidX activity 1.13.0).
 *
 * Callers: [ScannerClient.parseResult] (the result is a failed scan) and the shell's App Lock
 * marker disarm (I3s). Reads only the result code, the action and the presence of the extra;
 * the intent and the exception are not logged, stored or forwarded.
 */
fun isIntentSenderStartFailure(resultCode: Int, data: Intent?): Boolean =
    resultCode == Activity.RESULT_CANCELED &&
        data?.action == StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST &&
        data.hasExtra(StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION)
