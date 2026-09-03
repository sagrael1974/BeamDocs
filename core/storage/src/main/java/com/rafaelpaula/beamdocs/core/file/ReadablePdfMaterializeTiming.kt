package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString

/**
 * The privacy-safe vocabulary for one readable-PDF materialization.
 *
 * Timing telemetry is the one place where a document's own numbers are tempting to log. A byte
 * count is a fingerprint, so the size is reported as a coarse bucket and never as a value; the
 * purpose and status are closed sets, and the path never appears at all. Keeping the mapping here,
 * apart from the cache that calls it, is what lets it be asserted directly.
 */
internal fun readablePdfMaterializeTimingMetadata(
    durationMs: Long,
    purpose: ReadablePdfPurpose,
    status: String,
    encrypted: Boolean,
    fileSizeBytes: Long?,
    pageCount: Int? = null
): PrivacyMetadata =
    PrivacyMetadata.of(
        "durationMs" to PrivacySafeString.count(durationMs),
        "purpose" to PrivacySafeString.safe(purpose.name.lowercase()),
        "status" to PrivacySafeString.safe(status),
        "encrypted" to PrivacySafeString.flag(encrypted),
        "fileSizeBucket" to PrivacySafeString.safe(fileSizeBytes.toRoundedFileSizeBucket()),
        "pageCount" to PrivacySafeString.count(pageCount ?: 0),
        "dispatcher" to PrivacySafeString.safe("io")
    )

private fun Long?.toRoundedFileSizeBucket(): String =
    when {
        this == null -> "unknown"
        this <= 0L -> "0b"
        this < 64L * 1024L -> "lt_64kb"
        this < 1024L * 1024L -> "64kb_1mb"
        this < 10L * 1024L * 1024L -> "1mb_10mb"
        this < 50L * 1024L * 1024L -> "10mb_50mb"
        else -> "50mb_plus"
    }
