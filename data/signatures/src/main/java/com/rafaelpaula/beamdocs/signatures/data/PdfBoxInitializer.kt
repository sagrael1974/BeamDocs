package com.rafaelpaula.beamdocs.signatures.data

import android.content.Context
import android.os.SystemClock
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lazily initializes pdfbox-android's asset-backed resource loader exactly once, off the
 * app-start path — it's only needed the first time an overlay signature is produced. The
 * one-off cost is logged (`pdfbox_init`) so §D1's init-time budget can be verified.
 */
@Singleton
class PdfBoxInitializer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val privacyLogger: PrivacyLogger
) {
    @Volatile
    private var initialized = false

    @Synchronized
    fun ensureInitialized() {
        if (initialized) return
        val startMs = SystemClock.elapsedRealtime()
        PDFBoxResourceLoader.init(context.applicationContext)
        initialized = true
        privacyLogger.debug(
            SafeErrorCode.of("pdfbox_init"),
            PrivacyMetadata.of(
                "duration_ms" to PrivacySafeString.count(SystemClock.elapsedRealtime() - startMs)
            )
        )
    }
}
