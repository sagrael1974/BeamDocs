package com.rafaelpaula.beamdocs.localization

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * M1-AC5: the theme is chosen on its row as Systemowy / Jasny / Ciemny, so `theme_system` names the
 * system mode in every locale (the terms table for PL, EN and DE; the other five follow their own
 * word in `language_system`). Read from the real `strings.xml` of `:core:ui`, the strings canon.
 */
class ThemeChoiceStringContractTest {

    @Test
    fun `theme_system names the system mode in each of the eight locales`() {
        val found = localeDirectories().associate { directory -> directory.name to themeSystemOf(directory) }
        assertEquals(Expected, found)
    }

    private fun localeDirectories(): List<File> =
        repositoryRoot.resolve(ResRoot).listFiles { file ->
            file.isDirectory && (file.name == "values" || file.name.startsWith("values-")) &&
                file.resolve("strings.xml").isFile
        }.orEmpty().sortedBy { it.name }

    private fun themeSystemOf(directory: File): String? =
        ThemeSystem.find(directory.resolve("strings.xml").readText(Charsets.UTF_8))?.groupValues?.get(1)

    private companion object {
        const val ResRoot = "core/ui/src/main/res"
        val ThemeSystem = Regex("""<string name="theme_system">([^<]*)</string>""")
        val Expected = mapOf(
            "values" to "System",
            "values-de" to "System",
            "values-es" to "Sistema",
            "values-fr" to "Syst\u00e8me",
            "values-it" to "Sistema",
            "values-nl" to "Systeem",
            "values-pl" to "Systemowy",
            "values-pt" to "Sistema"
        )

        val repositoryRoot: File = generateSequence(File(checkNotNull(System.getProperty("user.dir"))).absoluteFile) {
            it.parentFile
        }.first { it.resolve("settings.gradle.kts").isFile }
    }
}
