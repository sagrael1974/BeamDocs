package com.rafaelpaula.beamdocs.core.artifact

import java.util.UUID

/**
 * Persistent identity of a single stored artifact (ADR-1).
 *
 * The value is a canonical lowercase UUID. It identifies the *artifact*, never the document, and is
 * never surfaced in logs, analytics or user-visible strings, which is why [toString] is redacted and
 * why no failure path in this package echoes a rejected input back to the caller.
 */
@JvmInline
value class ArtifactId(val value: String) {

    init {
        require(isCanonical(value)) { "ArtifactId must be a canonical lowercase UUID." }
    }

    override fun toString(): String = "ArtifactId(redacted)"

    companion object {
        private val CANONICAL_UUID =
            Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

        fun isCanonical(value: String): Boolean = CANONICAL_UUID.matches(value)

        fun parseOrNull(value: String?): ArtifactId? =
            value?.takeIf(::isCanonical)?.let(::ArtifactId)
    }
}

/**
 * Mints new artifact identities. Injected rather than called statically so migration and
 * materialisation tests can pin the identities they assert on.
 */
fun interface ArtifactIdFactory {
    fun newId(): ArtifactId
}

object RandomArtifactIdFactory : ArtifactIdFactory {
    override fun newId(): ArtifactId = ArtifactId(UUID.randomUUID().toString())
}

/**
 * The artifact kinds the registry knows about.
 *
 * [token] is the persisted discriminator written by [ArtifactRefCodec]; it is part of the storage
 * format and must never change once a release has written it.
 */
enum class ArtifactKind(val token: String) {
    DOCUMENT_PDF("dpdf"),
    DOCUMENT_THUMBNAIL("dthumb"),
    DOCUMENT_TEXT_ARTIFACT("dtext"),
    STAGED_PDF("spdf");

    fun refOf(id: ArtifactId): ArtifactRef = when (this) {
        DOCUMENT_PDF -> DocumentPdfRef(id)
        DOCUMENT_THUMBNAIL -> DocumentThumbnailRef(id)
        DOCUMENT_TEXT_ARTIFACT -> DocumentTextArtifactRef(id)
        STAGED_PDF -> StagedPdfRef(id)
    }

    companion object {
        fun fromToken(token: String?): ArtifactKind? = entries.firstOrNull { it.token == token }
    }
}

/**
 * A typed reference to a stored artifact. It is not a path wrapper: nothing above the data layer can
 * derive a file name, a SAF URI or a document title from it.
 */
sealed class ArtifactRef {
    abstract val id: ArtifactId
    abstract val kind: ArtifactKind

    final override fun toString(): String = "${javaClass.simpleName}(redacted)"
}

data class DocumentPdfRef(override val id: ArtifactId) : ArtifactRef() {
    override val kind: ArtifactKind get() = ArtifactKind.DOCUMENT_PDF
}

data class DocumentThumbnailRef(override val id: ArtifactId) : ArtifactRef() {
    override val kind: ArtifactKind get() = ArtifactKind.DOCUMENT_THUMBNAIL
}

/**
 * OCR layout, text snapshot and derived-analysis artifacts. ADR-1 named three wrappers; ADR-3
 * requires refs for `DocumentOcrArtifactEntity` as well, so the fourth kind exists to keep the
 * registry able to represent every legacy locator the migration mints for.
 */
data class DocumentTextArtifactRef(override val id: ArtifactId) : ArtifactRef() {
    override val kind: ArtifactKind get() = ArtifactKind.DOCUMENT_TEXT_ARTIFACT
}

data class StagedPdfRef(override val id: ArtifactId) : ArtifactRef() {
    override val kind: ArtifactKind get() = ArtifactKind.STAGED_PDF
}
