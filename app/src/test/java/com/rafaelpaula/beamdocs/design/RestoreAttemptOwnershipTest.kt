package com.rafaelpaula.beamdocs.design

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The encrypted restore attempt has one owner, `EncryptedBackupCoordinator` (Options in B, B4): it
 * holds the picked file and the wrong-password state from the pick until the attempt ends. Before
 * B4 the screen kept the picked file in a local `remember` and called the restore itself, so a
 * second holder could keep a file the owner had already cleared. Nothing else in Settings may
 * start a restore, hold the picked file as UI state, or put a URI into the backup UI state.
 */
class RestoreAttemptOwnershipTest {

    @Test
    fun `only the coordinator calls the repository restore, the ViewModel only passes through`() {
        val coordinator = repositoryRoot.resolve(Coordinator)
        assertTrue("The restore attempt owner is missing: $Coordinator", coordinator.isFile)
        assertEquals(
            "The coordinator must call the repository restore exactly once.",
            1,
            RepositoryRestoreCall.findAll(coordinator.readText()).count()
        )
        assertTrue(
            "The coordinator must hold the picked file privately.",
            PrivateSource.containsMatchIn(coordinator.readText())
        )
        val files = kotlinFilesUnder(SettingsMain)
        assertTrue("No Kotlin file found under $SettingsMain; a guard over no file proves nothing.", files.size > 1)
        val strays = files.filter { file -> file.relative != Coordinator }.flatMap { file ->
            file.readLines().withIndex().filter { (_, line) ->
                RepositoryRestoreCall.containsMatchIn(line) ||
                    (CoordinatorRestoreCall.containsMatchIn(line) && line.trim() != ViewModelPassThrough)
            }.map { (index, line) -> "${file.relative}:${index + 1}: ${line.trim()}" }
        }
        assertTrue("Only $Coordinator may start a restore: $strays", strays.isEmpty())
        val passThroughs = files.filter { file -> file.relative == ViewModel }
            .flatMap { file -> file.readLines().filter { line -> line.trim() == ViewModelPassThrough } }
        assertEquals("The ViewModel pass-through is expected once: $ViewModelPassThrough", 1, passThroughs.size)
    }

    @Test
    fun `the backup UI state holds no URI`() {
        val text = repositoryRoot.resolve(UiState).readText()
        val block = UiStateBlock.find(text)?.groupValues?.get(1)
        assertTrue("EncryptedBackupUiState not found in $UiState", block != null)
        val properties = Property.findAll(checkNotNull(block)).map { match -> match.value.trim() }.toList()
        assertTrue("EncryptedBackupUiState declares no property; the guard matched nothing.", properties.isNotEmpty())
        val strays = properties.filter { property -> UriType.containsMatchIn(property.substringAfter(':')) }
        assertTrue("The picked file stays in the coordinator, never in UI state: $strays", strays.isEmpty())
    }

    @Test
    fun `no Settings UI file holds a picked file as Compose state`() {
        val files = kotlinFilesUnder(SettingsUi).filter { file -> file.relative != Coordinator }
        assertTrue("No Kotlin file found under $SettingsUi; a guard over no file proves nothing.", files.size > 1)
        val strays = files.flatMap { file ->
            file.readLines().withIndex().filter { (_, line) -> UriState.containsMatchIn(line) }
                .map { (index, line) -> "${file.relative}:${index + 1}: ${line.trim()}" }
        }
        assertTrue("The picked restore file belongs to $Coordinator: $strays", strays.isEmpty())
    }

    private fun kotlinFilesUnder(path: String): List<File> =
        repositoryRoot.resolve(path).walkTopDown().filter { file -> file.isFile && file.extension == "kt" }.toList()

    private val File.relative: String
        get() = path.replace(File.separatorChar, '/')
            .substringAfter("${repositoryRoot.path.replace(File.separatorChar, '/')}/")

    companion object {
        private const val SettingsMain = "feature/settings/src/main"
        private const val SettingsUi = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui"
        private const val Coordinator = "$SettingsUi/backup/EncryptedBackupCoordinator.kt"
        private const val ViewModel = "$SettingsUi/BackupSettingsViewModel.kt"
        private const val UiState = "$SettingsUi/SettingsUiState.kt"
        private const val ViewModelPassThrough =
            "fun restoreEncryptedBackup(passwordChars: CharArray) = encryptedBackup.restore(passwordChars)"

        /** A call of the repository's restore on any receiver. */
        private val RepositoryRestoreCall = Regex("""\.restoreEncryptedBackup\(""")

        /** A call of the coordinator's restore entry point. */
        private val CoordinatorRestoreCall = Regex("""\bencryptedBackup\.restore\(""")
        private val PrivateSource = Regex("""private var restoreSource: OperationalUri\?""")
        private val UiStateBlock =
            Regex("""data class EncryptedBackupUiState\((.*?)\r?\n\)""", RegexOption.DOT_MATCHES_ALL)
        private val Property = Regex("""\bval\s+\w+\s*:[^=\r\n]+""")
        private val UriType = Regex("""\b(OperationalUri|Uri)\b""")

        /** `remember`, `rememberSaveable` or `mutableStateOf` holding an `OperationalUri` on one line. */
        private val UriState = Regex("""\b(remember|rememberSaveable|mutableStateOf)\b.*\bOperationalUri\b""")

        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
