package com.rafaelpaula.beamdocs.core.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The status bar of `MainActivity`'s window stays transparent on every supported API
 * (`docs/design.md` -> Theme switch (F4a)): `enableEdgeToEdge()` in `MainActivity` makes it so, and no
 * production file paints it over. Below API 35 the platform draws a written colour over the screen,
 * which hid Start's Redesign B page under a Quiet Professional band; from API 35 it ignores the write.
 *
 * - No production Kotlin or Java file of any module assigns `statusBarColor` or calls
 *   `setStatusBarColor(` (themes, activities and helpers alike).
 * - No production XML file (themes, styles, manifests) sets `android:statusBarColor`.
 * - `MainActivity.kt` calls `enableEdgeToEdge()`, the one owner of the transparency.
 */
class StatusBarColorGuardTest {

    @Test
    fun noProductionSourceWritesTheStatusBarColour() {
        val root = findProjectRoot()
        val violations = productionSourceFiles(root)
            .filter { file -> SOURCE_WRITES.any { it.containsMatchIn(file.readText()) } }
            .map { it.relativeTo(root).invariantSeparatorsPath }
        assertTrue("production sources that write the status bar colour: $violations", violations.isEmpty())
    }

    @Test
    fun noProductionXmlSetsTheStatusBarColour() {
        val root = findProjectRoot()
        val violations = productionSourceFiles(root, setOf("xml"))
            .filter { XML_WRITE in it.readText() }
            .map { it.relativeTo(root).invariantSeparatorsPath }
        assertTrue("production XML that sets the status bar colour: $violations", violations.isEmpty())
    }

    @Test
    fun mainActivityKeepsTheStatusBarTransparent() {
        val mainActivity = File(findProjectRoot(), MAIN_ACTIVITY)
        assertTrue("$MAIN_ACTIVITY moved: update the guard", mainActivity.isFile)
        assertTrue("$MAIN_ACTIVITY no longer calls enableEdgeToEdge()", "enableEdgeToEdge()" in mainActivity.readText())
    }

    private companion object {
        const val MAIN_ACTIVITY = "app/src/main/java/com/rafaelpaula/beamdocs/MainActivity.kt"
        const val XML_WRITE = "android:statusBarColor"

        /** An assignment (not a comparison) to the property, and the Java setter. */
        val SOURCE_WRITES = listOf(Regex("""\bstatusBarColor\s*=(?!=)"""), Regex("""\bsetStatusBarColor\s*\("""))
    }
}
