package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import kotlin.time.TimeMark

/** Debug timings of [ShareManager]'s preparation steps; metadata carries a document ref, never a title or path. */
internal class ShareTimingLog(
    private val privacyLogger: PrivacyLogger
) {
    fun logSharePrepareTiming(
        document: ShareableDocument,
        startedAt: TimeMark,
        status: String,
        isFastPath: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("share_prepare_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(document.id).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "status" to PrivacySafeString.safe(status),
                "fastPath" to PrivacySafeString.flag(isFastPath)
            )
        )
    }

    fun logShareMaterializeTiming(
        document: ShareableDocument,
        startedAt: TimeMark,
        purpose: ReadablePdfPurpose,
        status: String,
        fastPath: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("share_materialize_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(document.id).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "purpose" to PrivacySafeString.safe(purpose.name.lowercase()),
                "status" to PrivacySafeString.safe(status),
                "fastPath" to PrivacySafeString.flag(fastPath)
            )
        )
    }

    fun logShareUriTiming(
        document: ShareableDocument,
        startedAt: TimeMark,
        purpose: ReadablePdfPurpose,
        status: String
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("share_uri_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(document.id).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "purpose" to PrivacySafeString.safe(purpose.name.lowercase()),
                "status" to PrivacySafeString.safe(status)
            )
        )
    }

    fun logShareCreateTiming(
        document: ShareableDocument,
        startedAt: TimeMark,
        purpose: ReadablePdfPurpose,
        status: String,
        fastPath: Boolean
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("share_create_timing"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(document.id).asMetadataValue(),
                "durationMs" to PrivacySafeString.count(startedAt.elapsedNow().inWholeMilliseconds),
                "purpose" to PrivacySafeString.safe(purpose.name.lowercase()),
                "status" to PrivacySafeString.safe(status),
                "fastPath" to PrivacySafeString.flag(fastPath)
            )
        )
    }
}
