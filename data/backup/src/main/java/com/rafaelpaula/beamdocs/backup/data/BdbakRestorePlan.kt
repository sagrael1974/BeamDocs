package com.rafaelpaula.beamdocs.backup.data

/**
 * Groups a staged archive into documents before anything is validated or committed.
 *
 * Before v3 every non-workspace entry is a PDF and a workspace payload that does not decode
 * degrades the restore to PDFs only, as it always has. A v3 archive is revision-aware: it requires
 * its workspace payload v2, every entry must be of a known kind, and every source, elements and
 * signature entry must be claimed exactly once by the edited document that names it. Anything else
 * is [BdbakRestorePlanResult.Invalid] — never a silent fallback to flattened documents.
 */
internal object BdbakRestorePlanner {

    fun plan(staged: BdbakRestoreStageResult.Success): BdbakRestorePlanResult {
        val workspace = staged.workspaceEntry?.let { entry ->
            runCatching { BdbakWorkspacePayloadCodec.decode(entry.plainFile.readBytes()) }.getOrNull()
        }
        if (staged.header.formatVersion < BDBAK_REVISION_MIN_FORMAT_VERSION) {
            val byRef = workspace?.documents?.associateBy { it.ref }.orEmpty()
            return BdbakRestorePlanResult.Ready(
                workspace,
                staged.documentEntries.map { entry -> BdbakRestoreDocument(entry, byRef[entry.manifestEntry.ref], null) }
            )
        }
        if (workspace == null || workspace.version != BDBAK_WORKSPACE_PAYLOAD_VERSION) return BdbakRestorePlanResult.Invalid

        val archived = staged.entries.filterNot { it === staged.workspaceEntry }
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
            BdbakRestoreDocument(current, workspaceDocument, revision)
        }
        if (archived.count { it.manifestEntry.kind in BDBAK_REVISION_ENTRY_KINDS } != claimed.size) {
            return BdbakRestorePlanResult.Invalid
        }
        return BdbakRestorePlanResult.Ready(workspace, documents)
    }
}

internal sealed interface BdbakRestorePlanResult {
    class Ready(
        val workspace: BdbakWorkspacePayload?,
        val documents: List<BdbakRestoreDocument>
    ) : BdbakRestorePlanResult

    data object Invalid : BdbakRestorePlanResult
}

/** One document of the archive: its current PDF entry and, when it was edited, its revision. */
internal class BdbakRestoreDocument(
    val current: BdbakStagedRestoreEntry,
    val workspace: BdbakWorkspaceDocument?,
    val revision: BdbakRestoreRevision?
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
