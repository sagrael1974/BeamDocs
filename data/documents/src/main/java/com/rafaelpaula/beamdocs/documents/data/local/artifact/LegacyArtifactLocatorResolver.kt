package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import javax.inject.Inject
import javax.inject.Singleton

/** What a locator column currently holds. */
sealed interface ArtifactLocator {

    /** The column already holds an encoded ref. */
    data class Ref(val ref: ArtifactRef) : ArtifactLocator

    /**
     * The column still holds a legacy path or SAF URI. The value stays inside the data layer; it is
     * never handed to a contract above it and never logged.
     */
    data class Legacy(val value: String) : ArtifactLocator

    /** Nothing stored, or a value neither shape accepts. */
    data object Absent : ArtifactLocator
}

/**
 * Tells the shapes of a locator column apart: a ref, a legacy path, or nothing.
 *
 * Since D3 group 1 nothing *reads* through a legacy path of a PDF, thumbnail or staged column, and
 * the 26 → 27 escrow is no longer consulted. The shape is still needed by the readers that keep a
 * path on purpose: the OCR text columns (path, inline text or ref, D1 F1), and until D3 group 2 the
 * deletion of a legacy file.
 *
 * **Dispatcher.** [classify] is pure string work and does no IO.
 */
@Singleton
class LegacyArtifactLocatorResolver @Inject constructor() {

    /**
     * A well-formed ref of another kind is [ArtifactLocator.Absent], not a legacy path: a value that
     * decodes as a ref is never a file name, so falling back would resolve the wrong artifact.
     */
    fun classify(raw: String?, expectedKind: ArtifactKind): ArtifactLocator {
        if (ArtifactRefCodec.isLegacyLocator(raw)) return ArtifactLocator.Legacy(requireNotNull(raw))
        val value = raw?.takeIf { it.isNotBlank() } ?: return ArtifactLocator.Absent
        val ref = ArtifactRefCodec.decodeOrNull(value, expectedKind) ?: return ArtifactLocator.Absent
        return ArtifactLocator.Ref(ref)
    }
}
