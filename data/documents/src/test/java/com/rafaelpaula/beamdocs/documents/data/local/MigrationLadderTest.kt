package com.rafaelpaula.beamdocs.documents.data.local

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins [AppDatabase.ALL_MIGRATIONS] to the versions that actually exist.
 *
 * The list is now the single place a new migration is registered, which makes forgetting it the
 * one remaining way to ship a version Room cannot reach. That failure is quiet in the worst way:
 * everything compiles, every unit test passes, and the app throws `A migration from N to N+1 was
 * required but not found` on the first upgrade of a real database. It already happened once, to an
 * instrumentation test that kept its own ladder.
 *
 * Both halves are derived. The exported schemas say which version is current; the list says which
 * versions it can climb through.
 */
class MigrationLadderTest {

    @Test
    fun theLadderIsUnbrokenFromOneToTheNewestExportedSchema() {
        val steps = AppDatabase.ALL_MIGRATIONS
            .map { it.startVersion to it.endVersion }
            .sortedBy { it.first }

        assertEquals(
            "Every migration must move exactly one version, with no gap and no repeat.",
            (1 until newestExportedSchema()).map { it to it + 1 },
            steps,
        )
    }

    private fun newestExportedSchema(): Int {
        val directory = repoRoot().resolve(SCHEMA_DIR)
        check(directory.isDirectory) { "Exported schemas are not at $SCHEMA_DIR any more." }

        return checkNotNull(
            directory.listFiles()
                .orEmpty()
                .filter { it.isFile && it.extension == "json" }
                .mapNotNull { it.nameWithoutExtension.toIntOrNull() }
                .maxOrNull()
        ) { "No exported schema found in $SCHEMA_DIR." }
    }

    private fun repoRoot(): File = generateSequence(
        File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
    ) { it.parentFile }
        .first { it.resolve("settings.gradle.kts").isFile }

    private companion object {
        const val SCHEMA_DIR =
            "data/documents/schemas/com.rafaelpaula.beamdocs.documents.data.local.AppDatabase"
    }
}
