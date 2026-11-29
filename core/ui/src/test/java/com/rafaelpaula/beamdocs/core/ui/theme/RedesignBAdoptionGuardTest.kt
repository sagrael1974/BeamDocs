package com.rafaelpaula.beamdocs.core.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Screens stay unchanged while the Redesign B colours, type and shapes land (AC3): no production source of any
 * module, apart from the new Redesign B files, mentions `RedesignB`, and no production Kotlin,
 * Java or XML file other than `RedesignBType.kt` names the bundled Bricolage Grotesque font (the bare resource name `bricolage_grotesque`, so an alias or `getIdentifier` is caught too). The shipped source sets of
 * every module are inputs of this test task (the repository-scanning convention in
 * `core/ui/build.gradle.kts`), so a reference added in an untouched module reruns and fails it. A
 * source reaches the B roles only by naming a `RedesignB...` symbol, so the text match is the whole
 * boundary for the first check; the font check also reads the XML files (resources, manifests) for
 * `@font/bricolage_grotesque`.
 * Delete this guard in the slice that adopts the Redesign B palette and type (F4).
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
    fun noOtherProductionFileLoadsTheBricolageFont() {
        val root = findProjectRoot()
        val violations = productionSourceFiles(root, SOURCE_EXTENSIONS + "xml")
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { it != "$THEME/RedesignBType.kt" }
            .filter { path -> File(root, path).readText().let { text -> FONT_REFERENCES.any { it in text } } }
        assertTrue("production files that name the Bricolage font before the theme switch: $violations", violations.isEmpty())
    }

    @Test
    fun theNewFilesAreWhereTheGuardExpectsThem() {
        val root = findProjectRoot()
        NEW_FILES.forEach { path -> assertTrue("$path moved: update the guard", File(root, path).isFile) }
    }

    /** Every file with one of [extensions] (`.kt` and `.java` by default) of the `main`, `debug` and `release` source sets of every module. */
    private fun productionSourceFiles(root: File, extensions: Set<String> = SOURCE_EXTENSIONS): List<File> =
        root.walkTopDown()
            .onEnter { directory -> directory == root || directory.name !in IGNORED_DIRECTORIES || isInsideSourceTree(directory, root) }
            .filter { it.isDirectory && it.name == "src" && File(it.parentFile, "build.gradle.kts").isFile }
            .flatMap { src -> SOURCE_SETS.map { File(src, it) }.filter { it.isDirectory }.asSequence() }
            .flatMap { sourceSet -> sourceSet.walkTopDown().filter { it.isFile && it.extension in extensions } }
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
        val NEW_FILES = setOf("$THEME/RedesignBColor.kt", "$THEME/RedesignBPalette.kt", "$THEME/RedesignBType.kt", "$THEME/RedesignBShape.kt")
        val FONT_REFERENCES = listOf("bricolage_grotesque")
        val SOURCE_SETS = listOf("main", "debug", "release")
        val SOURCE_EXTENSIONS = setOf("kt", "java")
        val IGNORED_DIRECTORIES = setOf(".git", ".gradle", ".idea", ".kotlin", ".claude", "build", "build-logic", "tmp", "node_modules")
    }
}
