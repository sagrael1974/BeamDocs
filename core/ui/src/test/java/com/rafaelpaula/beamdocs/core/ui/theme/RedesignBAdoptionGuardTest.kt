package com.rafaelpaula.beamdocs.core.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Screens reach Redesign B only through the screen registry (AC3 of F4a, kept by step 2): no
 * production source of any module, apart from the four Redesign B files and the theme-switch files
 * (`BeamDesign.kt`, `BeamSnackbarColors.kt`, `BeamScreen.kt`, `BeamScreenTheme.kt`), mentions
 * `RedesignB`; no production source of any module outside the theme-switch files (`BeamDesign.kt`,
 * `Theme.kt`, `BeamColors.kt`, `BeamSnackbarColors.kt`, `BeamSnackbarHost.kt`, `BeamScreen.kt`,
 * `BeamScreenTheme.kt`) names `BeamDesign` (a design cannot be handed to a theme without naming the
 * type, so a literal, a variable and a multi-line call are all caught); the production
 * `ScannerAppTheme` call in `MainActivity.kt` has no `design` argument; and no production Kotlin,
 * Java or XML file other than `RedesignBType.kt` names the bundled Bricolage Grotesque font (the bare resource name `bricolage_grotesque`, so an alias or `getIdentifier` is caught too). The shipped source sets of
 * every module are inputs of this test task (the repository-scanning convention in
 * `core/ui/build.gradle.kts`), so a reference added in an untouched module reruns and fails it. A
 * source reaches the B roles only by naming a `RedesignB...` symbol, so the text match is the whole
 * boundary for the first check; the font check also reads the XML files (resources, manifests) for
 * `@font/bricolage_grotesque`.
 * A screen opts in only by an entry in `RedesignBScreens` and its one `BeamScreenTheme(BeamScreen.X)`
 * wrapper (`BeamScreenRegistryTest`, `BeamScreenThemeCallSiteTest`), so it never names either symbol.
 * Keep this guard until the last screen has migrated.
 */
class RedesignBAdoptionGuardTest {

    @Test
    fun noPreExistingProductionSourceReferencesRedesignB() {
        val root = findProjectRoot()
        val violations = productionSourceFiles(root)
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { it !in REDESIGN_B_FILES }
            .filter { File(root, it).readText().contains("RedesignB") }
        assertTrue("production sources that reference RedesignB outside the theme switch: $violations", violations.isEmpty())
    }

    @Test
    fun noProductionSourceOutsideTheThemeSwitchNamesBeamDesign() {
        val root = findProjectRoot()
        val violations = productionSourceFiles(root)
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { it !in BEAM_DESIGN_FILES }
            .filter { File(root, it).readText().contains("BeamDesign") }
        assertTrue("production sources that name BeamDesign, so opt a screen into a design: $violations", violations.isEmpty())
    }

    @Test
    fun theProductionThemeRootCallPassesNoDesign() {
        val root = findProjectRoot()
        val text = File(root, MAIN_ACTIVITY).readText()
        val calls = Regex("""ScannerAppTheme\(""").findAll(text).map { callArguments(text, it.range.last + 1) }.toList()
        assertTrue("$MAIN_ACTIVITY must call ScannerAppTheme", calls.isNotEmpty())
        val violations = calls.filter { Regex("""\bdesign\b""").containsMatchIn(it) }
        assertTrue("$MAIN_ACTIVITY passes a design to ScannerAppTheme: $violations", violations.isEmpty())
    }

    /** The text from [start] (just after an opening parenthesis) to its matching closing parenthesis. */
    private fun callArguments(text: String, start: Int): String {
        var depth = 1
        var index = start
        while (index < text.length && depth > 0) {
            when (text[index]) {
                '(' -> depth++
                ')' -> depth--
            }
            index++
        }
        return text.substring(start, index)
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
        (REDESIGN_B_FILES + BEAM_DESIGN_FILES + MAIN_ACTIVITY).forEach { path -> assertTrue("$path moved: update the guard", File(root, path).isFile) }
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
        const val MAIN_ACTIVITY = "app/src/main/java/com/rafaelpaula/beamdocs/MainActivity.kt"
        val REDESIGN_B_SOURCES = setOf("$THEME/RedesignBColor.kt", "$THEME/RedesignBPalette.kt", "$THEME/RedesignBType.kt", "$THEME/RedesignBShape.kt")
        val SCREEN_OPT_IN_FILES = setOf("$THEME/BeamScreen.kt", "$THEME/BeamScreenTheme.kt")
        val REDESIGN_B_FILES =
            REDESIGN_B_SOURCES + setOf("$THEME/BeamDesign.kt", "$THEME/BeamSnackbarColors.kt") + SCREEN_OPT_IN_FILES
        val BEAM_DESIGN_FILES = setOf(
            "$THEME/BeamDesign.kt",
            "$THEME/Theme.kt",
            "$THEME/BeamColors.kt",
            "$THEME/BeamSnackbarColors.kt",
            "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamSnackbarHost.kt"
        ) + SCREEN_OPT_IN_FILES
        val FONT_REFERENCES = listOf("bricolage_grotesque")
        val SOURCE_SETS = listOf("main", "debug", "release")
        val SOURCE_EXTENSIONS = setOf("kt", "java")
        val IGNORED_DIRECTORIES = setOf(".git", ".gradle", ".idea", ".kotlin", ".claude", "build", "build-logic", "tmp", "node_modules")
    }
}
