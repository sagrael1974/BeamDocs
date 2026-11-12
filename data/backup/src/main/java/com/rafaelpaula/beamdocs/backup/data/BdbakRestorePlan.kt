package com.rafaelpaula.beamdocs.backup.data

/**
 * Groups a staged archive into documents before anything is validated or committed.
 *
 * Before v3 every non-workspace entry is a PDF and a workspace payload that does not decode
 * degrades the restore to PDFs only, as it always has. A v3 archive is revision-aware: it requires
 * its workspace payload v2, every entry must be of a known kind, and every source, elements and
 * signature entry must be claimed exactly once by the edited document that names it. Anything else
 * is [BdbakRestorePlanResult.Invalid] — never a silent fallback to flattened documents.
 *
 * Each format requires its own payload version (v3 -> payload v2, v4 -> payload v3). From v4 on
 * (BK2a) every PDF has exactly one workspace record and every record names a PDF: a missing record,
 * a duplicate or orphaned `ref` is invalid, and the record's DQ10 group A is restored as archived.
 * Before v4 the planner hands every document [BdbakDocumentOrigin.V1_TO_V3_DEFAULTS].
 *
 * The saved signature (BK2c, payload v3) is validated here, before anything is reserved: the codec
 * checks the field's type, base64, the shared size cap and the PNG header's dimensions, and
 * [signatureDecoder] proves the image decodes. Any failure is [BdbakRestorePlanResult.Invalid].
 */
internal object BdbakRestorePlanner {

    fun plan(staged: BdbakRestoreStageResult.Success, signatureDecoder: SavedSignatureImageDecoder): BdbakRestorePlanResult {
        val workspace = staged.workspaceEntry?.let { entry ->
            runCatching { BdbakWorkspacePayloadCodec.decode(entry.plainBytes) }.getOrNull()
        }
        if (staged.header.formatVersion < BDBAK_REVISION_MIN_FORMAT_VERSION) {
            val byRef = workspace?.documents?.associateBy { it.ref }.orEmpty()
            return BdbakRestorePlanResult.Ready(
                workspace,
                staged.documentEntries.map { entry ->
                    BdbakRestoreDocument(entry, byRef[entry.manifestEntry.ref], null, BdbakDocumentOrigin.V1_TO_V3_DEFAULTS)
                }
            )
        }
        val formatVersion = staged.header.formatVersion
        if (workspace == null || workspace.version != bdbakRequiredWorkspacePayloadVersion(formatVersion)) {
            return BdbakRestorePlanResult.Invalid
        }
        workspace.savedSignature?.let { png ->
            if (!signatureDecoder.decodes(png.bytes)) return BdbakRestorePlanResult.Invalid
        }
        val archivedOrigin = formatVersion >= BDBAK_DOCUMENT_ORIGIN_MIN_FORMAT_VERSION
        if (archivedOrigin && !hasExactlyOneRecordPerPdf(staged, workspace)) return BdbakRestorePlanResult.Invalid

        val archived = staged.entries
        if (archived.any { it.manifestEntry.kind != BDBAK_DOCUMENT_PDF_KIND && it.manifestEntry.kind !in BDBAK_REVISION_ENTRY_KINDS }) {
            return BdbakRestorePlanResult.Invalid
        }
        val byRef = archived.associateBy { it.manifestEntry.ref }
        val workspaceDocuments = workspace.documents.associateBy { it.ref }
        val claimed = mutableSetOf<String>()
        fun claim(ref: String, kind: String): BdbakStagedRestoreEntry? =
            byRef[ref]?.takeIf { it.manifestEntry.kind == kind && claimed.add(ref) }

        val documents = staged.documentEntries.map { current ->
            val workspaceDocument = workspaceDocuments[current.manifestEntry.ref]
            val revision = workspaceDocument?.revision?.let { archivedRevision ->
                BdbakRestoreRevision(
                    revision = archivedRevision.revision,
                    source = claim(archivedRevision.sourceRef, BDBAK_SOURCE_PDF_KIND) ?: return BdbakRestorePlanResult.Invalid,
                    elements = claim(archivedRevision.elementsRef, BDBAK_ELEMENTS_KIND) ?: return BdbakRestorePlanResult.Invalid,
                    signature = archivedRevision.signatureRef?.let { ref ->
                        claim(ref, BDBAK_SIGNATURE_KIND) ?: return BdbakRestorePlanResult.Invalid
                    }
                )
            }
            val origin = if (archivedOrigin) {
                workspaceDocument?.origin ?: return BdbakRestorePlanResult.Invalid
            } else {
                BdbakDocumentOrigin.V1_TO_V3_DEFAULTS
            }
            BdbakRestoreDocument(current, workspaceDocument, revision, origin)
        }
        if (archived.count { it.manifestEntry.kind in BDBAK_REVISION_ENTRY_KINDS } != claimed.size) {
            return BdbakRestorePlanResult.Invalid
        }
        return BdbakRestorePlanResult.Ready(workspace, documents, workspace.savedSignature)
    }

    private fun hasExactlyOneRecordPerPdf(staged: BdbakRestoreStageResult.Success, workspace: BdbakWorkspacePayload): Boolean {
        val recordRefs = workspace.documents.map { it.ref }
        val pdfRefs = staged.documentEntries.map { it.manifestEntry.ref }
        return recordRefs.size == recordRefs.toSet().size && recordRefs.toSet() == pdfRefs.toSet()
    }
}

internal sealed interface BdbakRestorePlanResult {
    /**
     * [savedSignature] is set only once validated, from a payload v3 (format v4); an older format
     * never carries one.
     */
    class Ready(
        val workspace: BdbakWorkspacePayload?,
        val documents: List<BdbakRestoreDocument>,
        val savedSignature: BdbakSavedSignaturePng? = null
    ) : BdbakRestorePlanResult

    data object Invalid : BdbakRestorePlanResult
}

/** One document of the archive: its current PDF entry and, when it was edited, its revision. */
internal class BdbakRestoreDocument(
    val current: BdbakStagedRestoreEntry,
    val workspace: BdbakWorkspaceDocument?,
    val revision: BdbakRestoreRevision?,
    /** Decided by the planner: archived for v4, [BdbakDocumentOrigin.V1_TO_V3_DEFAULTS] before. */
    val origin: BdbakDocumentOrigin
) {
    override fun toString(): String = "BdbakRestoreDocument(redacted)"
}

internal class BdbakRestoreRevision(
    val revision: Long,
    val source: BdbakStagedRestoreEntry,
    val elements: BdbakStagedRestoreEntry,
    val signature: BdbakStagedRestoreEntry?
) {
    override fun toString(): String = "BdbakRestoreRevision(redacted)"
}
