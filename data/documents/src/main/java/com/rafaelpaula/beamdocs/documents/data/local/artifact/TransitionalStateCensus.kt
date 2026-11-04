package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.sqlite.db.SupportSQLiteDatabase
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec

/**
 * Counts the transitional database state that version 34 removes (maintainability plan, D2).
 *
 * The drain is proven when every counter is zero; a counter that stays above zero keeps its
 * mechanism and blocks its D3 group. The census only reads, and it reads only through
 * [SupportSQLiteDatabase], so the D3 migration can run the same rule inside its transaction instead
 * of copying it. Whether a column holds a path is [ArtifactRefCodec.isLegacyLocator], the rule the
 * dual-read falls back on.
 *
 * Files are not counted here: the derived OCR cache files, the legacy deletion payloads and the
 * prepared storage-migration journal are counted on the device by `scripts/drain_report.sh`.
 *
 * Privacy: the result holds counts under fixed keys and nothing else. No document id, path, title,
 * ref or stored owner value leaves this object; an owner type the enum does not know is counted
 * under [UNKNOWN_OWNER] instead of being echoed.
 */
object TransitionalStateCensus {

    const val UNKNOWN_OWNER = "unknown"

    fun count(db: SupportSQLiteDatabase, nowMillis: Long): TransitionalStateCounts {
        val counters = LinkedHashMap<String, Int>()
        counters += migrationPendingByOwner(db)
        counters += documentColumnPaths(db)
        counters += sessionColumnPaths(db)
        TRANSITIONAL_TABLES.forEach { table ->
            counters["rows.$table"] = countOf(db, "SELECT COUNT(*) FROM `$table`")
        }
        counters["commit_journal.overdue"] = countOf(
            db,
            "SELECT COUNT(*) FROM artifact_commit_journal WHERE createdAt <= ?",
            nowMillis - ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
        )
        return TransitionalStateCounts(counters)
    }

    private fun migrationPendingByOwner(db: SupportSQLiteDatabase): Map<String, Int> {
        val counts = LinkedHashMap<String, Int>()
        ArtifactOwnerType.entries.forEach { type -> counts[pendingKey(type.name)] = 0 }
        counts[pendingKey(UNKNOWN_OWNER)] = 0
        val known = ArtifactOwnerType.entries.mapTo(HashSet()) { it.name }
        db.query("SELECT ownerType FROM artifact_registry WHERE state = 'MIGRATION_PENDING'").use { cursor ->
            while (cursor.moveToNext()) {
                val stored = if (cursor.isNull(0)) null else cursor.getString(0)
                val key = pendingKey(stored?.takeIf { it in known } ?: UNKNOWN_OWNER)
                counts[key] = counts.getValue(key) + 1
            }
        }
        return counts
    }

    /**
     * A legacy `fileUri` with a `DOCUMENT_PDF` registry row is waiting for the materializer; one
     * without it only gets that row when something reads the document (D1, F7), so it is counted on
     * its own.
     */
    private fun documentColumnPaths(db: SupportSQLiteDatabase): Map<String, Int> {
        val minted = HashSet<String>()
        db.query(
            "SELECT ownerId FROM artifact_registry WHERE ownerType = ?",
            arrayOf<Any?>(ArtifactOwnerType.DOCUMENT_PDF.name)
        ).use { cursor ->
            while (cursor.moveToNext()) if (!cursor.isNull(0)) minted += cursor.getString(0)
        }
        val counts = LinkedHashMap<String, Int>()
        counts[FILE_URI_MINTED] = 0
        counts[FILE_URI_UNMINTED] = 0
        DOCUMENT_REF_COLUMNS.forEach { column -> counts[pathKey("documents", column)] = 0 }
        val columns = (listOf("CAST(id AS TEXT)", "fileUri") + DOCUMENT_REF_COLUMNS).joinToString()
        db.query("SELECT $columns FROM documents").use { cursor ->
            while (cursor.moveToNext()) {
                if (ArtifactRefCodec.isLegacyLocator(cursor.getString(1))) {
                    val key = if (cursor.getString(0) in minted) FILE_URI_MINTED else FILE_URI_UNMINTED
                    counts[key] = counts.getValue(key) + 1
                }
                DOCUMENT_REF_COLUMNS.forEachIndexed { index, column ->
                    if (ArtifactRefCodec.isLegacyLocator(cursor.getString(index + 2))) {
                        val key = pathKey("documents", column)
                        counts[key] = counts.getValue(key) + 1
                    }
                }
            }
        }
        return counts
    }

    private fun sessionColumnPaths(db: SupportSQLiteDatabase): Map<String, Int> {
        val counts = LinkedHashMap<String, Int>()
        SESSION_REF_COLUMNS.forEach { column -> counts[pathKey("pending_scan_sessions", column)] = 0 }
        db.query("SELECT ${SESSION_REF_COLUMNS.joinToString()} FROM pending_scan_sessions").use { cursor ->
            while (cursor.moveToNext()) {
                SESSION_REF_COLUMNS.forEachIndexed { index, column ->
                    if (ArtifactRefCodec.isLegacyLocator(cursor.getString(index))) {
                        val key = pathKey("pending_scan_sessions", column)
                        counts[key] = counts.getValue(key) + 1
                    }
                }
            }
        }
        return counts
    }

    private fun countOf(db: SupportSQLiteDatabase, sql: String, vararg args: Any?): Int =
        db.query(sql, args).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    private fun pendingKey(owner: String) = "migration_pending.${owner.lowercase()}"

    private fun pathKey(table: String, column: String) = "paths.$table.$column"

    private const val FILE_URI_MINTED = "paths.documents.fileUri.minted"
    private const val FILE_URI_UNMINTED = "paths.documents.fileUri.unminted"

    /** Every `documents` locator column except `fileUri`, which is split by [documentColumnPaths]. */
    private val DOCUMENT_REF_COLUMNS = listOf(
        "thumbnailUri",
        "currentPdfRef",
        "editingPayloadRef",
        "signatureSnapshotRef",
        "sourceThumbnailRef"
    )

    private val SESSION_REF_COLUMNS = listOf("stagedPdfRef", "thumbnailRef")

    /** Tables version 34 drops (D1 final entity set). */
    private val TRANSITIONAL_TABLES = listOf(
        "document_ocr_derived_caches",
        "pending_artifact_locators",
        "pending_smart_summary_cleanup",
        "legacy_artifact_delete_intents"
    )
}

/** Counts under fixed keys, in a fixed order. See [TransitionalStateCensus] for what is counted. */
class TransitionalStateCounts(val counters: Map<String, Int>) {

    val isDrained: Boolean get() = counters.values.all { it == 0 }

    /** `key=count` lines and a closing verdict; safe to print, because there is nothing else in it. */
    fun reportLines(): List<String> =
        counters.map { (key, value) -> "$key=$value" } + "verdict=${if (isDrained) "drained" else "not_drained"}"

    override fun toString(): String = "TransitionalStateCounts(${reportLines().joinToString()})"
}
