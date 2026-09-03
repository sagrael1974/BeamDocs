package com.rafaelpaula.beamdocs.documents.data.local.artifact

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pins the two columns that still hold a raw filesystem path: `pending_artifact_locators.locator`
 * and `pending_smart_summary_cleanup.locator`.
 *
 * Everything else on the artifact path stopped storing paths long ago, and a deletion intent keeps
 * its locator encrypted outside Room entirely. These two survived because they are not a runtime
 * store at all: the only code that ever writes them is `MIGRATION_26_27`, which lifts pre-registry
 * locators out of the owner columns during an upgrade. A database created at the current version
 * makes both tables and never puts a row in either.
 *
 * That is the whole reason they were not encrypted: encrypting a column no shipped device can hold
 * a row in buys nothing, and the runtime migration it would need touches the materialisation path.
 * The argument holds only as long as the write site stays singular -- one runtime insert and the
 * plaintext path is real again, on every device, with nothing to notice it. This test is that
 * notice.
 *
 * If a runtime writer is ever genuinely needed, this test is not the thing to relax: encrypt the
 * column first, then come back and rewrite what this pins.
 */
class EscrowLocatorWriteSiteTest {

    @Test
    fun `only the upgrade migration ever writes a plaintext escrow locator`() {
        val writes = mainSources()
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { index, line ->
                    val mentionsTable = escrowTables.any { line.contains(it) }
                    val isWrite = writeKeywords.any { line.contains(it) }
                    if (mentionsTable && isWrite) {
                        "${file.relativeTo(sourceRoot).invariantSeparatorsPath}:${index + 1}"
                    } else {
                        null
                    }
                }
            }
            .toList()

        assertTrue(
            "A plaintext escrow locator may only be written by the 26 -> 27 upgrade. New write " +
                "sites:\n" + writes.joinToString(separator = "\n"),
            writes.all { it.startsWith(MIGRATION_FILE) }
        )
        // One insert per table, both inside MIGRATION_26_27. A second one is a new writer even
        // when it sits in the same file.
        assertEquals(escrowTables.size, writes.size)
    }

    @Test
    fun `no dao offers a room write for an escrow locator row`() {
        val offenders = mainSources()
            .filter { file ->
                val text = file.readText()
                escrowEntities.any { text.contains(it) } && roomWriteAnnotations.any { text.contains(it) }
            }
            .map { it.relativeTo(sourceRoot).invariantSeparatorsPath }
            .toList()

        assertTrue(
            "An escrow locator entity may be read and deleted, never written:\n" +
                offenders.joinToString(separator = "\n"),
            offenders.isEmpty()
        )
    }

    private fun mainSources(): Sequence<File> =
        sourceRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }

    private companion object {
        val sourceRoot = File("src/main/java")
        const val MIGRATION_FILE =
            "com/rafaelpaula/beamdocs/documents/data/local/AppDatabase.kt"

        val escrowTables = listOf("pending_artifact_locators", "pending_smart_summary_cleanup")
        val escrowEntities =
            listOf("PendingArtifactLocatorEntity", "PendingSmartSummaryCleanupEntity")
        val writeKeywords = listOf("INSERT", "REPLACE INTO", "UPDATE ")
        val roomWriteAnnotations = listOf("@Insert", "@Update", "@Upsert")
    }
}
