package com.rafaelpaula.beamdocs.core.artifact

/**
 * Encodes and decodes the persisted form of an [ArtifactRef].
 *
 * Format is `<kind token>:<canonical uuid>`. The kind travels with the value so a decode can reject
 * a ref that was read from the wrong column instead of silently returning the wrong artifact type.
 *
 * Decoding never throws and never echoes the rejected input: [ArtifactRefDecodeResult.Rejected]
 * carries a reason only, because the raw value can be a legacy file path.
 */
object ArtifactRefCodec {

    private const val SEPARATOR = ':'

    fun encode(ref: ArtifactRef): String = "${ref.kind.token}$SEPARATOR${ref.id.value}"

    /**
     * Decodes [raw]. When [expectedKind] is given, a well-formed ref of another kind is rejected
     * with [ArtifactRefRejection.KIND_MISMATCH] rather than returned.
     */
    fun decode(raw: String?, expectedKind: ArtifactKind? = null): ArtifactRefDecodeResult {
        if (raw.isNullOrEmpty()) return ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.EMPTY)

        val separatorIndex = raw.indexOf(SEPARATOR)
        if (separatorIndex <= 0 || separatorIndex == raw.lastIndex) {
            return ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.MALFORMED)
        }
        if (raw.indexOf(SEPARATOR, separatorIndex + 1) != -1) {
            return ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.MALFORMED)
        }

        val kind = ArtifactKind.fromToken(raw.substring(0, separatorIndex))
            ?: return ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.UNKNOWN_KIND)
        if (expectedKind != null && kind != expectedKind) {
            return ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.KIND_MISMATCH)
        }

        val id = ArtifactId.parseOrNull(raw.substring(separatorIndex + 1))
            ?: return ArtifactRefDecodeResult.Rejected(ArtifactRefRejection.MALFORMED_ID)

        return ArtifactRefDecodeResult.Decoded(kind.refOf(id))
    }

    /**
     * Convenience for call sites that already know the column they read. Returns `null` for every
     * rejection, so use [decode] where the reason has to be logged or acted on.
     */
    fun decodeOrNull(raw: String?, expectedKind: ArtifactKind): ArtifactRef? =
        (decode(raw, expectedKind) as? ArtifactRefDecodeResult.Decoded)?.ref

    /**
     * True when [raw] is shaped like an encoded ref. Dual-read (slice 4B) uses this to tell a ref
     * column value apart from a legacy path without attempting a full decode.
     */
    fun looksLikeRef(raw: String?): Boolean {
        val separatorIndex = raw?.indexOf(SEPARATOR) ?: return false
        return separatorIndex > 0 && ArtifactKind.fromToken(raw.substring(0, separatorIndex)) != null
    }

    /**
     * True when a locator column holds a legacy path or SAF URI rather than a ref: a non-blank value
     * that is not shaped like one. The single rule for that shape: the dual-read falls back on it, and
     * the version 34 drain census counts it, so the two can never disagree about a column.
     */
    fun isLegacyLocator(raw: String?): Boolean = !raw.isNullOrBlank() && !looksLikeRef(raw)
}

sealed interface ArtifactRefDecodeResult {
    data class Decoded(val ref: ArtifactRef) : ArtifactRefDecodeResult
    data class Rejected(val reason: ArtifactRefRejection) : ArtifactRefDecodeResult
}

enum class ArtifactRefRejection {
    EMPTY,
    MALFORMED,
    UNKNOWN_KIND,
    KIND_MISMATCH,
    MALFORMED_ID
}
