package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScanBoundaryTest {
    @Test
    fun scanViewModelDoesNotOwnAndroidLauncherOrIntentParsing() {
        val source = projectFile(
            "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt"
        ).readText()
        val imports = importPattern.findAll(source).map { it.groupValues[1] }.toList()

        val forbiddenImports = imports.filter { importName ->
            importName.startsWith("android.app.") ||
                importName.startsWith("android.content.") ||
                importName.startsWith("androidx.activity.result.") ||
                importName == "com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient"
        }

        assertTrue(
            "ScanViewModel must stay free of Android launcher/Intent imports: $forbiddenImports",
            forbiddenImports.isEmpty()
        )
        assertFalse(source.contains("IntentSenderRequest"))
        assertFalse(source.contains("ActivityResult"))
        assertFalse(source.contains("fun handleScanResult("))
        assertTrue(source.contains("fun onScannerResult(result: ScannerResult)"))
    }

    @Test
    fun launchScannerEffectCarriesOnlyCleanScanParameters() {
        val source = projectFile(
            "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanUiState.kt"
        ).readText()

        assertTrue(source.contains("data class LaunchScanner("))
        assertTrue(source.contains("val pageLimit: Int"))
        listOf(
            "IntentSender",
            "IntentSenderRequest",
            "Intent",
            "Activity",
            "ActivityResult",
            "Launcher",
            "Uri",
            "ScannerClient"
        ).forEach { forbiddenToken ->
            assertFalse(
                "ScanUiEffect.LaunchScanner must not carry platform token/type $forbiddenToken",
                source.contains(forbiddenToken)
            )
        }
    }

    @Test
    fun appShellMapsActivityResultThroughCoreScannerBeforeCallingViewModel() {
        val source = projectFile("app/src/main/java/com/rafaelpaula/beamdocs/navigation/NavGraph.kt").readText()

        assertTrue(source.contains("scannerClient.startScan("))
        assertTrue(source.contains("onLaunchRequest = scanLauncher::launch"))
        assertTrue(source.contains("scannerClient.parseResult(result.resultCode, result.data)"))
        assertTrue(source.contains("scanViewModel.onScannerResult("))
        assertFalse(source.contains("scanViewModel.handleScanResult("))
    }

    private fun projectFile(relativePath: String): File =
        rootDir.resolve(relativePath).also { file ->
            assertTrue("Missing project file: ${file.invariantSeparatorsPath}", file.isFile)
        }

    private companion object {
        val rootDir: File = File("..").canonicalFile
        val importPattern = Regex("""^\s*import\s+([A-Za-z0-9_.*]+)""", RegexOption.MULTILINE)
    }
}
