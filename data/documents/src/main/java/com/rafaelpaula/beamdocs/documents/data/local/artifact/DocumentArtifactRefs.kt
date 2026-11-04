package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The typed sibling of [DocumentArtifactPaths] (slice S0-c2).
 *
 * [DocumentArtifactPaths] answers "what file does this column read from"; this class answers "what
 * artifact is this column about". A consumer that only needs to *identify* the artifact — pre-save
 * header recognition, the A4 copy writer — takes the ref and never sees a path, which is what lets
 * the platform-boundary gate stop matching those call sites.
 *
 * Both classes read the same column through the same [LegacyArtifactLocatorResolver.classify], so
 * they cannot disagree about which shape a column holds.
 *
 * **A column holding a legacy path identifies nothing** (D3 group 1). Until then a path got a
 * `MIGRATION_PENDING` ref minted here on its first read; the D2 drain proved no such column is
 * left, so a read now writes nothing at all.
 *
 * **Dispatcher.** Classification is pure string work; this class does no IO. The members stay
 * `suspend` so their callers' contract does not change.
 */
@Singleton
class DocumentArtifactRefs @Inject constructor(
    private val locators: LegacyArtifactLocatorResolver
) {

    /**
     * The artifact `documents.fileUri` identifies for the document with [documentId], or `null`
     * when the column is empty, holds a legacy path or holds a value of another kind.
     */
    @Suppress("RedundantSuspendModifier")
    suspend fun pdfRef(documentId: Long, stored: String?): DocumentPdfRef? {
        if (documentId <= 0L) return null
        return refOf(stored, ArtifactKind.DOCUMENT_PDF) as? DocumentPdfRef
    }

    /**
     * The artifact `pending_scan_sessions.stagedPdfRef` identifies for [sessionId], or `null` when
     * the column is empty, holds a legacy path or holds a value of another kind.
     */
    @Suppress("RedundantSuspendModifier")
    suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef? {
        if (sessionId.isBlank()) return null
        return refOf(stored, ArtifactKind.STAGED_PDF) as? StagedPdfRef
    }

    private fun refOf(stored: String?, kind: ArtifactKind) =
        (locators.classify(stored, kind) as? ArtifactLocator.Ref)?.ref
}
