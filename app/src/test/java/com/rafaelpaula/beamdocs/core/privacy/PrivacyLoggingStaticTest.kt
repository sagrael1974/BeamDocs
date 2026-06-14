package com.rafaelpaula.beamdocs.core.privacy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PrivacyLoggingStaticTest {
    @Test
    fun mainCodeUsesTimberOnlyAtBootstrapAndPrivacyLoggerBoundary() {
        val root = File(requireNotNull(System.getProperty("user.dir")))
        val allowed = setOf(
            "src/main/java/com/rafaelpaula/beamdocs/ScannerApp.kt",
            "src/main/java/com/rafaelpaula/beamdocs/core/privacy/PrivacyLogger.kt"
        )

        val offenders = File(root, "src/main/java")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { file ->
                val relativePath = file.relativeTo(root).invariantSeparatorsPath
                relativePath !in allowed && file.readText().contains("timber.log.Timber")
            }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .toList()

        assertTrue("Direct Timber imports outside privacy boundary: $offenders", offenders.isEmpty())
    }

    @Test
    fun touchedPrivacyFlowsDoNotLogRawThrowablePathsOrExceptionMessages() {
        val root = File(requireNotNull(System.getProperty("user.dir")))
        val files = listOf(
            "src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupWorker.kt",
            "src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFileManager.kt",
            "src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt",
            "src/main/java/com/rafaelpaula/beamdocs/core/file/PdfPageRenderer.kt",
            "src/main/java/com/rafaelpaula/beamdocs/core/ocr/OcrManager.kt",
            "src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupManifestWriter.kt",
            "src/main/java/com/rafaelpaula/beamdocs/backup/data/ExternalPdfBackupWriter.kt",
            "src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/OcrWorkProcessor.kt",
            "src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/DocumentAnalyzer.kt",
            "src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsViewModel.kt",
            "src/main/java/com/rafaelpaula/beamdocs/scanner/cleanup/AndroidPdfScanEnhancer.kt",
            "src/main/java/com/rafaelpaula/beamdocs/scanner/scannerapi/ScannerClient.kt",
            "src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt",
            "src/main/java/com/rafaelpaula/beamdocs/signatures/data/PdfSigningRepository.kt",
            "src/main/java/com/rafaelpaula/beamdocs/signatures/data/SignatureRepository.kt"
        )
        val forbidden = listOf(
            Regex("""import\s+timber\.log\.Timber"""),
            Regex("""Timber\.[ewdi]\("""),
            Regex("""Timber\.e\(\s*[A-Za-z_][A-Za-z0-9_]*\s*,"""),
            Regex("""Timber\.w\(\s*[A-Za-z_][A-Za-z0-9_]*\s*,"""),
            Regex("""Timber\.[ewd]\([^)]*\$(pdfPath|fileName|path|currentPath|newName|uri)"""),
            Regex("""\.message\??""")
        )

        files.forEach { relativePath ->
            val text = File(root, relativePath).readText()
            forbidden.forEach { pattern ->
                assertFalse(
                    "Forbidden privacy logging pattern ${pattern.pattern} in $relativePath",
                    pattern.containsMatchIn(text)
                )
            }
        }
    }
}
