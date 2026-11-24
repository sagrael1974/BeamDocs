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
        assertFalse(source.contains("OperationalUri.from(result.uri)"))
        assertFalse(source.contains("fun handleScanResult("))
        assertTrue(source.contains("fun onScannerResult(result: ScannerResult)"))
    }

    @Test
    fun scannerResultDoesNotExposeRawUriToFeatureScan() {
        val source = projectFile(
            "core/scanner/src/main/java/com/rafaelpaula/beamdocs/scanner/scannerapi/ScannerResult.kt"
        ).readText()
        val imports = importPattern.findAll(source).map { it.groupValues[1] }.toList()

        assertFalse(
            "ScannerResult must not expose android.net.Uri in its public result model",
            imports.contains("android.net.Uri")
        )
        assertTrue(source.contains("import com.rafaelpaula.beamdocs.core.privacy.OperationalUri"))
        assertTrue(source.contains("data class PdfReady internal constructor(val uri: OperationalUri, val pageCount: Int)"))
        assertTrue(source.contains("ScannerResult.PdfReady(uri = OperationalUri.from(pdfUri), pageCount = pageCount)"))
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
        // The shell's scan wiring is split across the launcher holder and its
        // effects; the boundary is what matters, not which file holds it.
        val source = listOf(
            "app/src/main/java/com/rafaelpaula/beamdocs/navigation/NavGraph.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/navigation/ScanFlowLaunchers.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/navigation/ScanFlowEffects.kt"
        ).joinToString(separator = System.lineSeparator()) { path -> projectFile(path).readText() }

        assertTrue(source.contains("scannerClient.startScan("))
        assertTrue(source.contains("onLaunchRequest = { request ->"))
        assertTrue(source.contains("scanLauncher.launch("))
        assertTrue(source.contains("ActivityOptionsCompat.makeCustomAnimation(context, 0, 0)"))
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
