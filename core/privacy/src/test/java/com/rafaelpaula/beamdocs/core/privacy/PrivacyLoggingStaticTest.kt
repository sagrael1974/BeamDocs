package com.rafaelpaula.beamdocs.core.privacy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PrivacyLoggingStaticTest {
    @Test
    fun mainCodeUsesTimberOnlyAtBootstrapAndPrivacyLoggerBoundary() {
        val root = findProjectRoot()
        val allowed = setOf(
            "app/src/main/java/com/rafaelpaula/beamdocs/ScannerApp.kt",
            "core/privacy/src/main/java/com/rafaelpaula/beamdocs/core/privacy/PrivacyLogger.kt"
        )

        val sourceRoots = listOf(
            File(root, "app/src/main/java"),
            File(root, "core/privacy/src/main/java")
        )

        val offenders = sourceRoots
            .flatMap { sourceRoot ->
                sourceRoot
                    .walkTopDown()
                    .filter { it.isFile && it.extension == "kt" }
                    .filter { file ->
                        val relativePath = file.relativeTo(root).invariantSeparatorsPath
                        relativePath !in allowed && file.readText().contains("timber.log.Timber")
                    }
                    .map { it.relativeTo(root).invariantSeparatorsPath }
                    .toList()
            }

        assertTrue("Direct Timber imports outside privacy boundary: $offenders", offenders.isEmpty())
    }

    @Test
    fun touchedPrivacyFlowsDoNotLogRawThrowablePathsOrExceptionMessages() {
        val root = findProjectRoot()
        val files = listOf(
            "app/src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupWorker.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFileManager.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfPageRenderer.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/core/ocr/OcrManager.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupManifestWriter.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/backup/data/ExternalPdfBackupWriter.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/OcrWorkProcessor.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/DocumentAnalyzer.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsViewModel.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/scanner/cleanup/AndroidPdfScanEnhancer.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/scanner/scannerapi/ScannerClient.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/signatures/data/PdfSigningRepository.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/signatures/data/SignatureRepository.kt"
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

    private fun findProjectRoot(): File {
        var current = File(requireNotNull(System.getProperty("user.dir"))).absoluteFile
        while (current.parentFile != null) {
            if (File(current, "settings.gradle.kts").exists()) {
                return current
            }
            current = requireNotNull(current.parentFile)
        }
        error("Unable to locate BeamDocs project root")
    }
}
