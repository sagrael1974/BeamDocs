package com.rafaelpaula.beamdocs.architecture

import java.io.File
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtConstantExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps a database version bump from shipping without a migration proof.
 *
 * Every migration test names its own version pair as a literal, which is correct - a case that
 * followed the current version would stop testing the migration it was written for. The cost is
 * that nothing fails when a bump lands without a case: the suite stays green while the newest
 * migration has never been run. That is not a hypothetical. `AppDatabaseMigrationTest` once sat
 * pinned at 27 while the database had reached 29, and the two missing proofs were noticed by
 * reading the file, not by a red test.
 *
 * So the coverage itself is derived here instead of written down. The declared `@Database` version
 * and the exported schemas say which migrations exist; the `runMigrationsAndValidate` calls in
 * every `androidTest` source say which ones are exercised. What is asserted is the difference,
 * and it is pinned at the one target that predates this gate. A bump with no case makes that
 * difference grow, and the gate goes red on the version that has no proof.
 *
 * The pinned hole is not a licence to add a second. Closing it means deleting it from
 * [UNPROVEN_TARGETS], never adding to it.
 */
class DatabaseMigrationCoverageTest {

    @Test
    fun theDeclaredDatabaseVersionHasAnExportedSchema() {
        val declared = declaredDatabaseVersion()

        assertTrue(
            "Schema $declared.json is missing. Room exports it on a build of :data:documents; " +
                "a migration test cannot open a database at a version with no exported schema.",
            exportedVersions().contains(declared),
        )
    }

    @Test
    fun everyMigrationTargetIsExercisedExceptTheOneThatPredatesThisGate() {
        val exported = exportedVersions()
        val declared = declaredDatabaseVersion()

        // A target is reachable only when the version below it was exported too: without that
        // source schema no MigrationTestHelper case can create the database to migrate from.
        val targets = exported.filter { it <= declared && exported.contains(it - 1) }.toSet()
        val unproven = (targets - validatedTargets()).sorted()

        assertEquals(
            "A migration target with no runMigrationsAndValidate case anywhere in androidTest. " +
                "Add the case next to the migration, or close a listed hole by removing it from " +
                "UNPROVEN_TARGETS.",
            UNPROVEN_TARGETS.sorted(),
            unproven,
        )
    }

    private fun declaredDatabaseVersion(): Int {
        val source = appDatabaseFile()
        val file = KotlinSourceAnalyzer.parse(
            sourceKey = source.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath,
            source = source.readText(),
        )
        val database = PsiTreeUtil.findChildrenOfType(file, KtAnnotationEntry::class.java)
            .single { it.shortName?.asString() == "Database" }
        val version = database.valueArguments
            .single { it.getArgumentName()?.asName?.asString() == "version" }
            .getArgumentExpression()

        return requireNotNull((version as? KtConstantExpression)?.text?.toIntOrNull()) {
            "@Database version is not an integer literal, so this gate can no longer read it."
        }
    }

    private fun validatedTargets(): Set<Int> = androidTestFiles().flatMap { source ->
        val file = KotlinSourceAnalyzer.parse(
            sourceKey = source.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath,
            source = source.readText(),
        )
        PsiTreeUtil.findChildrenOfType(file, KtCallExpression::class.java)
            .filter { call ->
                (call.calleeExpression as? KtNameReferenceExpression)
                    ?.getReferencedName() == MIGRATION_VALIDATION_CALL
            }
            .map { call -> versionArgumentOf(call, source) }
    }.toSet()

    /**
     * The target version of one `runMigrationsAndValidate` call: the `version` argument by name, or
     * the second positional one. A computed argument is a hole in what the gate can see, so it
     * fails here rather than quietly counting as no coverage at all.
     */
    private fun versionArgumentOf(call: KtCallExpression, source: File): Int {
        val arguments = call.valueArguments
        val expression = arguments
            .firstOrNull { it.getArgumentName()?.asName?.asString() == "version" }
            ?.getArgumentExpression()
            ?: arguments.getOrNull(1)?.getArgumentExpression()

        return requireNotNull((expression as? KtConstantExpression)?.text?.toIntOrNull()) {
            "${source.name}: a $MIGRATION_VALIDATION_CALL target that is not an integer literal " +
                "cannot be counted as coverage."
        }
    }

    private fun exportedVersions(): Set<Int> = schemaDir()
        .listFiles()
        .orEmpty()
        .filter { it.isFile && it.extension == "json" }
        .mapNotNull { it.nameWithoutExtension.toIntOrNull() }
        .toSet()

    private fun schemaDir(): File {
        val directory = ProductionSourceCorpus.rootDir.resolve(SCHEMA_DIR)
        check(directory.isDirectory) { "Exported schemas are not at $SCHEMA_DIR any more." }
        return directory
    }

    private fun appDatabaseFile(): File {
        val file = ProductionSourceCorpus.rootDir.resolve(APP_DATABASE_FILE)
        check(file.isFile) { "AppDatabase is not at $APP_DATABASE_FILE any more." }
        return file
    }

    /** Every module's instrumentation sources, found by walking rather than by a module list. */
    private fun androidTestFiles(): List<File> = ProductionSourceCorpus.rootDir
        .walkTopDown()
        .onEnter { it.name != "build" && it.name != ".git" && it.name != ".claude" }
        .filter { it.isFile && it.extension == "kt" && it.invariantPath().contains("/androidTest/") }
        .toList()

    private fun File.invariantPath(): String =
        relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath

    private companion object {

        const val MIGRATION_VALIDATION_CALL = "runMigrationsAndValidate"

        const val APP_DATABASE_FILE =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/" +
                "AppDatabase.kt"

        const val SCHEMA_DIR =
            "data/documents/schemas/com.rafaelpaula.beamdocs.documents.data.local.AppDatabase"

        /**
         * The one target that was already unproven when this gate was written: the 26 -> 27 escrow
         * upgrade. `EscrowLocatorWriteSiteTest` pins its write site, and nothing validates the
         * schema that upgrade produces, which is why it does not count as coverage here.
         */
        val UNPROVEN_TARGETS = setOf(27)
    }
}
