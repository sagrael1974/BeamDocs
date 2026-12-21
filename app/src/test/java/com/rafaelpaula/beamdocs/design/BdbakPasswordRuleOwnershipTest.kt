package com.rafaelpaula.beamdocs.design

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The archive password rule has one owner, `BdbakPasswordRules` (Options in B, B3). Before it the
 * create and restore dialogs each held their own `password.length >= 8`, so the two could drift
 * apart without any test noticing. The password dialogs may only ask the owner.
 */
class BdbakPasswordRuleOwnershipTest {

    @Test
    fun `the password dialogs hold no length and no length comparison of their own`() {
        val dialogs = repositoryRoot.resolve(ComponentsRoot).listFiles().orEmpty()
            .filter { file -> file.isFile && file.extension == "kt" && file.name.startsWith(DialogPrefix) }
        assertTrue(
            "No $DialogPrefix*.kt found under $ComponentsRoot; a guard over no file proves nothing.",
            dialogs.isNotEmpty()
        )
        val strays = dialogs.flatMap { file ->
            file.readLines().withIndex()
                .filter { (_, line) -> ForbiddenInDialog.any { pattern -> pattern.containsMatchIn(line) } }
                .map { (index, line) -> "${file.name}:${index + 1}: ${line.trim()}" }
        }
        assertTrue("Password dialogs must ask BdbakPasswordRules ($Owner): $strays", strays.isEmpty())
    }

    @Test
    fun `only the rule owner names the minimum length in Settings`() {
        val owner = repositoryRoot.resolve(Owner)
        assertTrue("The password rule owner is missing: $Owner", owner.isFile)
        val mentions = repositoryRoot.resolve(SettingsMain)
            .walkTopDown()
            .filter { file -> file.isFile && file.extension == "kt" && MinLength.containsMatchIn(file.readText()) }
            .map { file -> file.invariantPath.substringAfter("${repositoryRoot.invariantPath}/") }
            .toList()
        assertEquals(listOf(Owner), mentions)
    }

    private val File.invariantPath: String
        get() = path.replace(File.separatorChar, '/')

    companion object {
        private const val SettingsMain = "feature/settings/src/main"
        private const val ComponentsRoot =
            "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/components"
        private const val Owner =
            "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/backup/BdbakPasswordRules.kt"
        private const val DialogPrefix = "EncryptedBackupPassword"

        private val MinLength = Regex("""\bMIN_LENGTH\b""")

        /** A `.length` read, any `MIN_` constant, or a comparison with a numeric literal. */
        private val ForbiddenInDialog = listOf(
            Regex("""\.length\b"""),
            Regex("""\bMIN_"""),
            Regex("""[<>]=?\s*\d"""),
            Regex("""\d\s*[<>]=?"""),
        )

        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
