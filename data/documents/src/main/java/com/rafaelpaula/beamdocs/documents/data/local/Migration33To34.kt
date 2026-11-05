package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rafaelpaula.beamdocs.documents.data.local.artifact.TransitionalCensusMismatchException
import com.rafaelpaula.beamdocs.documents.data.local.artifact.TransitionalStateCensus
import com.rafaelpaula.beamdocs.documents.data.local.artifact.TransitionalStateCounts

/**
 * Version 33 -> 34 (maintainability plan, D3 group 5): drops the four bridge tables, and nothing
 * else. Kept columns are not touched, because removing one means rebuilding its table.
 *
 * It runs [TransitionalStateCensus] first, inside the migration's transaction, and refuses before
 * its first `DROP TABLE` while anything the bridges carried is still there: a row in a dropped
 * table, a path in a `documents` or `pending_scan_sessions` locator column, or any
 * `migration_pending.*` row, `unknown` included. A v33 database that lacks a dropped table is
 * refused too: it is not the database this step was proven on. The throw rolls the transaction
 * back, so the database stays at 33 with every row as it was (D0 step 7).
 *
 * `commit_journal.overdue` alone does not refuse: version 34 keeps the journal and its recovery.
 * That is why this rule is its own and not [TransitionalStateCounts.isDrained], which covers every
 * counter. A counter that none of the groups below claims refuses as [UNCLASSIFIED], so a counter
 * added to the census later is not silently let through.
 */
internal object Migration33To34 : Migration(
    TransitionalStateCensus.SCHEMA_WITH_BRIDGES,
    TransitionalStateCensus.SCHEMA_WITHOUT_BRIDGES
) {
    const val TRANSITIONAL_ROWS = "transitional_rows"
    const val DOCUMENT_PATHS = "document_paths"
    const val SESSION_PATHS = "session_paths"
    const val MIGRATION_PENDING = "migration_pending"
    const val TABLE_MISSING = TransitionalCensusMismatchException.TABLE_MISSING
    const val UNCLASSIFIED = "unclassified"

    /** Census key prefix -> refusal code. */
    private val REFUSING_GROUPS = linkedMapOf(
        "rows." to TRANSITIONAL_ROWS,
        "paths.documents." to DOCUMENT_PATHS,
        "paths.pending_scan_sessions." to SESSION_PATHS,
        "migration_pending." to MIGRATION_PENDING
    )

    /** The one counter that never refuses: an open commit is recovered on 34 as on 33. */
    private const val NOT_REFUSING = "commit_journal.overdue"

    override fun migrate(db: SupportSQLiteDatabase) {
        val refusals = refusalsOf(db, System.currentTimeMillis())
        if (refusals.isNotEmpty()) throw Schema34MigrationRefusedException(refusals)
        TransitionalStateCensus.DROPPED_TABLES.forEach { table -> db.execSQL("DROP TABLE `$table`") }
    }

    private fun refusalsOf(db: SupportSQLiteDatabase, nowMillis: Long): Set<String> {
        val counts = try {
            TransitionalStateCensus.count(db, nowMillis, schema = startVersion)
        } catch (_: TransitionalCensusMismatchException) {
            return setOf(TABLE_MISSING)
        }
        return refusalsOf(counts)
    }

    internal fun refusalsOf(counts: TransitionalStateCounts): Set<String> =
        counts.counters
            .filter { (key, value) -> value > 0 && key != NOT_REFUSING }
            .keys
            .mapTo(sortedSetOf()) { key ->
                REFUSING_GROUPS.entries.firstOrNull { (prefix, _) -> key.startsWith(prefix) }?.value
                    ?: UNCLASSIFIED
            }
}

/**
 * `MIGRATION_33_34` refused. The message is built from the fixed codes of [Migration33To34] only:
 * no count, path, ref or title.
 */
class Schema34MigrationRefusedException(val codes: Set<String>) :
    IllegalStateException("MIGRATION_33_34 refused: ${codes.joinToString(",")}")
