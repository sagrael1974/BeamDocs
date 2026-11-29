package com.rafaelpaula.beamdocs.core.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Screens stay unchanged while the Redesign B colours land (AC4a): no production source of any
 * module, apart from the two new Redesign B files, mentions `RedesignB`. The shipped source sets of
 * every module are inputs of this test task (the repository-scanning convention in
 * `core/ui/build.gradle.kts`), so a reference added in an untouched module reruns and fails it. A
 * source reaches the B roles only by naming a `RedesignB...` symbol, so the text match is the whole
 * boundary; resource files are not scanned.
 * Delete this guard in the slice that adopts the Redesign B palette (F4).
 */
class RedesignBAdoptionGuardTest {

    @Test
    fun noPreExistingProductionSourceReferencesRedesignB() {
        val root = findProjectRoot()
        val violations = productionSourceFiles(root)
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { it !in NEW_FILES }
            .filter { File(root, it).readText().contains("RedesignB") }
        assertTrue("production sources that reference RedesignB before the theme switch: $violations", violations.isEmpty())
    }

    @Test
    fun theTwoNewFilesAreWhereTheGuardExpectsThem() {
        val root = findProjectRoot()
        NEW_FILES.forEach { path -> assertTrue("$path moved: update the guard", File(root, path).isFile) }
    }

    /** Every `.kt` and `.java` file of the `main`, `debug` and `release` source sets of every module. */
    private fun productionSourceFiles(root: File): List<File> =
        root.walkTopDown()
            .onEnter { directory -> directory == root || directory.name !in IGNORED_DIRECTORIES || isInsideSourceTree(directory, root) }
            .filter { it.isDirectory && it.name == "src" && File(it.parentFile, "build.gradle.kts").isFile }
            .flatMap { src -> SOURCE_SETS.map { File(src, it) }.filter { it.isDirectory }.asSequence() }
            .flatMap { sourceSet -> sourceSet.walkTopDown().filter { it.isFile && it.extension in SOURCE_EXTENSIONS } }
            .toList()

    /** A package folder named like an ignored output folder (`build`, `tmp`) inside `src` is still scanned. */
    private fun isInsideSourceTree(directory: File, root: File): Boolean =
        "src" in directory.relativeTo(root).invariantSeparatorsPath.split('/')

    private fun findProjectRoot(): File {
        var current: File? = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists()) return current
            current = current.parentFile
        }
        error("Unable to locate BeamDocs project root")
    }

    private companion object {
        const val THEME = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme"
        val NEW_FILES = setOf("$THEME/RedesignBColor.kt", "$THEME/RedesignBPalette.kt")
        val SOURCE_SETS = listOf("main", "debug", "release")
        val SOURCE_EXTENSIONS = setOf("kt", "java")
        val IGNORED_DIRECTORIES = setOf(".git", ".gradle", ".idea", ".kotlin", ".claude", "build", "build-logic", "tmp", "node_modules")
    }
}
