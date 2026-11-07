package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.sqlite.db.SupportSQLiteDatabase
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec

/**
 * Counts the transitional database state that version 34 removed, for `MIGRATION_33_34`
 * (maintainability plan, D3 group 5; cut to what the migration uses in D5).
 *
 * The census only reads, and it reads only through [SupportSQLiteDatabase], so `MIGRATION_33_34`
 * runs it inside its transaction before it drops anything, instead of copying the rule. Whether a
 * column holds a path is [ArtifactRefCodec.isLegacyLocator], the rule the dual-read fell back on.
 *
 * It reads only [SCHEMA_WITH_BRIDGES], and every table in [DROPPED_TABLES] must exist there; it is
 * counted under `rows.*`. Anything else throws [TransitionalCensusMismatchException] instead of
 * returning a partial answer, so a drift never reads as a zero.
 *
 * Privacy: the result holds counts under fixed keys and nothing else. No document id, path, title,
 * ref or stored owner value leaves this object; an owner type the enum does not know is counted
 * under [UNKNOWN_OWNER] instead of being echoed.
 */
object TransitionalStateCensus {

    const val UNKNOWN_OWNER = "unknown"

    /** The last schema with the bridge tables; the only version `MIGRATION_33_34` starts from. */
    const val SCHEMA_WITH_BRIDGES = 33

    /** The first schema without them; the version `MIGRATION_33_34` migrates to. */
    const val SCHEMA_WITHOUT_BRIDGES = 34

    /** Tables version 34 drops (D1 final entity set). */
    val DROPPED_TABLES: List<String> = listOf(
        "document_ocr_derived_caches",
        "pending_artifact_locators",
        "pending_smart_summary_cleanup",
        "legacy_artifact_delete_intents"
    )

    /**
     * Counts the state of [db] read as schema [schema]; the default is the version the database
     * reports. Throws [TransitionalCensusMismatchException] for any version other than
     * [SCHEMA_WITH_BRIDGES], or when one of the dropped tables is missing.
     */
    fun count(
        db: SupportSQLiteDatabase,
        nowMillis: Long,
        schema: Int = db.version
    ): TransitionalStateCounts {
        requireDroppedTablesMatch(db, schema)
        val counters = LinkedHashMap<String, Int>()
        counters += migrationPendingByOwner(db)
        counters += documentColumnPaths(db)
        counters += sessionColumnPaths(db)
        DROPPED_TABLES.forEach { table ->
            counters["rows.$table"] = countOf(db, "SELECT COUNT(*) FROM `$table`")
        }
        counters["commit_journal.overdue"] = countOf(
            db,
            "SELECT COUNT(*) FROM artifact_commit_journal WHERE createdAt <= ?",
            nowMillis - ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
        )
        return TransitionalStateCounts(counters)
    }

    private fun requireDroppedTablesMatch(db: SupportSQLiteDatabase, schema: Int) {
        if (schema != SCHEMA_WITH_BRIDGES) {
            throw TransitionalCensusMismatchException(TransitionalCensusMismatchException.UNKNOWN_SCHEMA)
        }
        val present = HashSet<String>()
        val placeholders = DROPPED_TABLES.joinToString { "?" }
        db.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ($placeholders)",
            DROPPED_TABLES.toTypedArray<Any?>()
        ).use { cursor ->
            while (cursor.moveToNext()) present += cursor.getString(0)
        }
        if (present.size != DROPPED_TABLES.size) {
            throw TransitionalCensusMismatchException(TransitionalCensusMismatchException.TABLE_MISSING)
        }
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
}

/**
 * The database is not a version-33 database with all of [TransitionalStateCensus.DROPPED_TABLES].
 * The message is one of the fixed codes below and nothing else.
 */
class TransitionalCensusMismatchException(val code: String) :
    IllegalStateException("Transitional census refused: $code") {

    companion object {
        const val TABLE_MISSING = "transitional_table_missing"
        const val UNKNOWN_SCHEMA = "unknown_schema"
    }
}

/** Counts under fixed keys, in a fixed order. See [TransitionalStateCensus] for what is counted. */
class TransitionalStateCounts(val counters: Map<String, Int>) {

    /** `key=count` pairs only; safe to print, because there is nothing else in it. */
    override fun toString(): String =
        "TransitionalStateCounts(${counters.entries.joinToString { (key, value) -> "$key=$value" }})"
}
