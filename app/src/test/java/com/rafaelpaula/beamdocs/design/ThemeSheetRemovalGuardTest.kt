package com.rafaelpaula.beamdocs.design

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M1-AC5: the theme is chosen on its row; the theme sheet, its overlay flag, its opener, its
 * miniature tokens and its title string are gone, and nothing in any module's sources or resources
 * reads them again. The needles are built from parts so this file does not find itself.
 */
class ThemeSheetRemovalGuardTest {

    @Test
    fun `no module source or resource names the removed theme sheet`() {
        val files = moduleSources()
        assertTrue("A guard over ${files.size} files proves nothing", files.size > MinimumFiles)
        val hits = files.flatMap { file ->
            val path = file.invariantPath.substringAfter("${repositoryRoot.invariantPath}/")
            file.readLines().withIndex().flatMap { (index, line) ->
                Needles.filter { line.contains(it) }.map { needle -> "$needle in $path:${index + 1}" }
            }
        }
        assertTrue("Removed theme sheet names are read again: $hits", hits.isEmpty())
    }

    private fun moduleSources(): List<File> =
        repositoryRoot.walkTopDown()
            .onEnter { dir -> dir == repositoryRoot || (!dir.name.startsWith(".") && dir.name != "build" && dir.name != "tmp") }
            .filter { file ->
                file.isFile &&
                    file.extension in Extensions &&
                    file.invariantPath.contains("/src/") &&
                    file.name != "ThemeSheetRemovalGuardTest.kt"
            }
            .toList()

    private val File.invariantPath: String
        get() = path.replace(File.separatorChar, '/')

    private companion object {
        const val MinimumFiles = 500
        val Extensions = setOf("kt", "kts", "xml", "java")
        val Needles = listOf(
            "ThemeSelection" + "Sheet",
            "themeSheet" + "Visible",
            "onOpenTheme" + "Sheet",
            "settingsTheme" + "Preview",
            "choose_" + "theme"
        )

        val repositoryRoot: File = generateSequence(File(checkNotNull(System.getProperty("user.dir"))).absoluteFile) {
            it.parentFile
        }.first { it.resolve("settings.gradle.kts").isFile }
    }
}
