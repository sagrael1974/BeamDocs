package com.rafaelpaula.beamdocs.core.privacy

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class PrivacyLoggingStaticTest {
    @Test
    fun touchedPrivacyFlowsDoNotLogRawThrowablePathsOrExceptionMessages() {
        val root = File(requireNotNull(System.getProperty("user.dir")))
        val files = listOf(
            "src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFileManager.kt",
            "src/main/java/com/rafaelpaula/beamdocs/core/file/PdfPageRenderer.kt",
            "src/main/java/com/rafaelpaula/beamdocs/core/ocr/OcrManager.kt",
            "src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupManifestWriter.kt",
            "src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/OcrWorkProcessor.kt",
            "src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsViewModel.kt",
            "src/main/java/com/rafaelpaula/beamdocs/scanner/cleanup/AndroidPdfScanEnhancer.kt",
            "src/main/java/com/rafaelpaula/beamdocs/scanner/scannerapi/ScannerClient.kt",
            "src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt",
            "src/main/java/com/rafaelpaula/beamdocs/signatures/data/PdfSigningRepository.kt",
            "src/main/java/com/rafaelpaula/beamdocs/signatures/data/SignatureRepository.kt"
        )
        val forbidden = listOf(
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
