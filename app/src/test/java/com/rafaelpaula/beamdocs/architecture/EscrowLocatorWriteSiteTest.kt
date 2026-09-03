package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the two columns that still hold a raw filesystem path:
 * `pending_artifact_locators.locator` and `pending_smart_summary_cleanup.locator`.
 *
 * Everything else on the artifact path stopped storing paths long ago, and a deletion intent keeps
 * its locator encrypted outside Room entirely. These two survived because they are not a runtime
 * store at all: the only code that ever writes them is `MIGRATION_26_27`, which lifts pre-registry
 * locators out of the owner columns during an upgrade. A database created at the current version
 * makes both tables and never puts a row in either, and no shipped release ever went through that
 * upgrade.
 *
 * That is the whole reason they were not encrypted: encrypting a column no device can hold a row in
 * buys nothing, and the runtime migration it would need touches the materialisation path. The
 * argument holds only as long as the write site stays singular. One runtime writer and the
 * plaintext path is real again, on every device, with nothing to notice it. This test is that
 * notice.
 *
 * It reads SQL through [KotlinSourceAnalyzer], not through line matching, because every interesting
 * way to write these tables hides from a line scanner: `INSERT OR REPLACE`, `INSERT ... SELECT`,
 * a statement concatenated across four lines, or a bare `execSQL` somewhere else entirely. What is
 * counted is the statement's write target, so a table read inside a subquery is not a write and a
 * table mentioned in prose is not SQL.
 *
 * If a runtime writer is ever genuinely needed, this test is not the thing to relax: encrypt the
 * column first, then come back and rewrite what this pins.
 */
class EscrowLocatorWriteSiteTest {

    @Test
    fun onlyTheUpgradeMigrationWritesAnEscrowLocatorRow() {
        val writes = ProductionSourceCorpus.models
            .flatMap { model -> model.sqlStatements }
            .filter { statement -> statement.writeTargets.any { it in ESCROW_TABLES } }

        assertEquals(
            "A plaintext escrow locator may only be written by the 26 -> 27 upgrade.",
            listOf(
                "$MIGRATION_FILE:$MIGRATION_PATH.migrate",
                "$MIGRATION_FILE:$MIGRATION_PATH.escrowAndRewritePendingOwners",
            ).sorted(),
            writes.map { "${it.sourceKey}:${it.declarationPath}" }.sorted(),
        )
    }

    @Test
    fun noDaoFunctionWritesAnEscrowLocatorRow() {
        val offenders = ProductionSourceCorpus.models
            .flatMap { model -> model.roomFunctions }
            .filter { function ->
                function.annotations.any { it in ROOM_WRITE_ANNOTATIONS } &&
                    function.referencedTypes.any { it in ESCROW_ENTITIES }
            }
            .map { "${it.sourceKey}:${it.name}" }

        assertEquals(
            "An escrow locator row may be read and deleted, never written.",
            emptyList<String>(),
            offenders,
        )
    }

    /**
     * The gate resolves a write target from the statement text, so a target assembled at runtime is
     * a hole in what it can see. Exactly one exists: the migration's rewrite of the owner columns,
     * which loops over a fixed owner list. A second one is not a smaller hole - it is a write
     * nobody can attribute, so it fails here and gets decided deliberately.
     */
    @Test
    fun theOnlyWriteThisGateCannotResolveIsTheOwnerColumnRewrite() {
        val unresolved = ProductionSourceCorpus.models
            .flatMap { model -> model.sqlStatements }
            .filter { statement -> SqlGrammar.INTERPOLATED_NAME in statement.writeTargets }
            .map { "${it.sourceKey}:${it.declarationPath}" }

        assertEquals(
            listOf("$MIGRATION_FILE:$MIGRATION_PATH.escrowAndRewritePendingOwners"),
            unresolved,
        )
    }

    private companion object {
        const val MIGRATION_FILE =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/AppDatabase.kt"
        const val MIGRATION_PATH = "AppDatabase.Companion.MIGRATION_26_27"

        val ESCROW_TABLES = setOf("pending_artifact_locators", "pending_smart_summary_cleanup")
        val ESCROW_ENTITIES =
            setOf("PendingArtifactLocatorEntity", "PendingSmartSummaryCleanupEntity")
        val ROOM_WRITE_ANNOTATIONS = setOf("Insert", "Update", "Upsert")
    }
}
