package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionResult
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognitionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

interface StagedPreSaveHeaderRecognitionUseCase {
    /** [stagedPdfRef] is the session's staged artifact; `null` yields [PreSaveHeaderRecognitionStatus.NO_SIGNAL]. */
    suspend operator fun invoke(
        sessionId: String,
        stagedPdfRef: StagedPdfRef?,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult
}

/**
 * Kept in the feature rather than pushed into the recogniser because its four telemetry events are
 * named `presave_header_staged_*`: one recogniser now serves both the staged and the final path, so
 * moving these down would emit staged-named events for final runs.
 */

class DefaultStagedPreSaveHeaderRecognitionUseCase @Inject constructor(
    private val recognizer: PreSaveHeaderRecognizer,
    private val privacyLogger: PrivacyLogger
) : StagedPreSaveHeaderRecognitionUseCase {
    override suspend operator fun invoke(
        sessionId: String,
        stagedPdfRef: StagedPdfRef?,
        createdAtMillis: Long
    ): PreSaveHeaderRecognitionResult {
        if (stagedPdfRef == null) {
            return PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.NO_SIGNAL)
        }
        val startedAt = System.currentTimeMillis()
        privacyLogger.debug(
            SafeErrorCode.of("presave_header_staged_started"),
            PrivacyMetadata.of("source" to PrivacySafeString.safe(SOURCE_STAGED))
        )
        val result = runCatching {
            recognizer.recognize(ref = stagedPdfRef, createdAtMillis = createdAtMillis)
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            PreSaveHeaderRecognitionResult(status = PreSaveHeaderRecognitionStatus.FAILED)
        }
        privacyLogger.debug(
            SafeErrorCode.of(result.toTelemetryEvent()),
            PrivacyMetadata.of(
                "status" to PrivacySafeString.safe(result.status.name.lowercase(Locale.US)),
                "confidenceBand" to PrivacySafeString.safe(result.confidenceBand.toTelemetryBand()),
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - startedAt),
                "source" to PrivacySafeString.safe(SOURCE_STAGED)
            )
        )
        return result
    }

    private fun PreSaveHeaderRecognitionResult.toTelemetryEvent(): String =
        when (status) {
            PreSaveHeaderRecognitionStatus.READY -> "presave_header_staged_done"
            PreSaveHeaderRecognitionStatus.NO_SIGNAL -> "presave_header_staged_no_signal"
            PreSaveHeaderRecognitionStatus.FAILED -> "presave_header_staged_failed"
            PreSaveHeaderRecognitionStatus.IDLE,
            PreSaveHeaderRecognitionStatus.RUNNING -> "presave_header_staged_failed"
        }

    private fun PreSaveHeaderConfidenceBand.toTelemetryBand(): String =
        name.lowercase(Locale.US)

    private companion object {
        const val SOURCE_STAGED = "staged"
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class StagedPreSaveHeaderRecognitionModule {
    @Binds
    abstract fun bindStagedPreSaveHeaderRecognitionUseCase(
        impl: DefaultStagedPreSaveHeaderRecognitionUseCase
    ): StagedPreSaveHeaderRecognitionUseCase
}
