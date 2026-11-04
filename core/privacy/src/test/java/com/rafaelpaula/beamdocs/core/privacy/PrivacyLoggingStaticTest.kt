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

        val violations = productionKotlinFiles(root)
            .filterNot { it.relativePath in allowed }
            .flatMap { sourceFile ->
                timberPatterns.mapNotNull { pattern ->
                    sourceFile.violationFor(pattern)
                }
            }

        assertTrue(
            "Direct Timber usage outside privacy boundary:\n${violations.joinToString(separator = "\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun touchedPrivacyFlowsDoNotLogRawThrowablePathsOrExceptionMessages() {
        val root = findProjectRoot()
        val files = listOf(
            "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupWorker.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFileManager.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/LegacyDeletionIntentStore.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PreparedMigrationJournal.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/ReadableThumbnailCache.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/ReadableCacheKey.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/ReadablePdfCache.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/ReadablePdfMaterializeTiming.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/SecureTextArtifactFiles.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/LegacyDeletionTargetPolicy.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/RetiredOcrCacheArtifactStore.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/TextArtifactDirectory.kt",
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/artifact/OcrDerivedCacheCleanup.kt",
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/artifact/TransitionalStateCensus.kt",
            "app/src/debug/java/com/rafaelpaula/beamdocs/debug/DrainReportReceiver.kt",
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/artifact/LegacyArtifactDeletionRecovery.kt",
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/artifact/RoomLegacyDeletionRecords.kt",
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/artifact/RoomDocumentThumbnailRows.kt",
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/artifact/DocumentThumbnailReplacer.kt",
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentThumbnailRepair.kt",
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfPageRenderer.kt",
            "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/OcrManager.kt",
            "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupManifestWriter.kt",
            "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/ExternalPdfBackupWriter.kt",
            "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/worker/OcrWorkProcessor.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/DocumentAnalyzer.kt",
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsViewModel.kt",
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/scan/cleanup/AndroidPdfScanEnhancer.kt",
            "core/scanner/src/main/java/com/rafaelpaula/beamdocs/scanner/scannerapi/ScannerClient.kt",
            "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt",
            "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/usecase/CreatePendingScanSessionUseCase.kt",
            "data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/PdfSigningRepository.kt",
            "data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/SignatureRepository.kt"
        )

        val violations = files
            .map { relativePath ->
                val file = File(root, relativePath)
                assertTrue("Expected privacy-sensitive source file to exist: $relativePath", file.isFile)
                SourceFile(root = root, module = moduleFor(relativePath), file = file)
            }
            .flatMap { sourceFile ->
                privacyLoggingLeakPatterns.mapNotNull { pattern ->
                    sourceFile.violationFor(pattern)
                }
            }

        assertFalse(
            "Forbidden privacy logging patterns:\n${violations.joinToString(separator = "\n")}",
            violations.isNotEmpty()
        )
    }

    private fun productionKotlinFiles(root: File): List<SourceFile> =
        productionSourceRoots(root).flatMap { sourceRoot ->
            sourceRoot.dir
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .map { SourceFile(root = root, module = sourceRoot.module, file = it) }
                .toList()
        }

    private fun productionSourceRoots(root: File): List<SourceRoot> =
        root.walkTopDown()
            .onEnter { directory ->
                directory == root || directory.name !in ignoredDirectories
            }
            .filter { directory ->
                directory.isDirectory && File(directory, "src/main/java").isDirectory
            }
            .map { moduleDir ->
                SourceRoot(
                    module = moduleDir.relativeTo(root).invariantSeparatorsPath.ifBlank { "." },
                    dir = File(moduleDir, "src/main/java")
                )
            }
            .toList()

    private fun SourceFile.violationFor(pattern: NamedPattern): Violation? =
        pattern.regex.takeIf { it.containsMatchIn(file.readText()) }?.let {
            Violation(
                module = module,
                relativePath = file.relativeTo(root).invariantSeparatorsPath,
                pattern = pattern.name
            )
        }

    private fun moduleFor(relativePath: String): String =
        relativePath.substringBefore("/src/main/java")

    private data class SourceRoot(
        val module: String,
        val dir: File
    )

    private data class SourceFile(
        val root: File,
        val module: String,
        val file: File
    ) {
        val relativePath: String
            get() = file.relativeTo(root).invariantSeparatorsPath
    }

    private data class NamedPattern(
        val name: String,
        val regex: Regex
    )

    private data class Violation(
        val module: String,
        val relativePath: String,
        val pattern: String
    ) {
        override fun toString(): String = "$module:$relativePath:$pattern"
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

    private companion object {
        val ignoredDirectories = setOf(
            ".git",
            ".gradle",
            ".idea",
            ".kotlin",
            ".venv",
            ".vscode",
            "build",
            "build-logic",
            "codex-skills",
            "design",
            "gradle",
            "ml",
            "qa",
            "scripts",
            "security_scans",
            "tmp_video_frames",
            "website"
        )

        val timberPatterns = listOf(
            NamedPattern(
                name = "direct_timber_import",
                regex = Regex("""import\s+timber\.log\.Timber""")
            ),
            NamedPattern(
                name = "direct_timber_call",
                regex = Regex("""\bTimber\.""")
            )
        )

        val privacyLoggingLeakPatterns = listOf(
            NamedPattern(
                name = "direct_timber_import",
                regex = Regex("""import\s+timber\.log\.Timber""")
            ),
            NamedPattern(
                name = "direct_timber_call",
                regex = Regex("""\bTimber\.[ewdi]\(""")
            ),
            NamedPattern(
                name = "raw_throwable_error_log",
                regex = Regex("""Timber\.e\(\s*[A-Za-z_][A-Za-z0-9_]*\s*,""")
            ),
            NamedPattern(
                name = "raw_throwable_warning_log",
                regex = Regex("""Timber\.w\(\s*[A-Za-z_][A-Za-z0-9_]*\s*,""")
            ),
            NamedPattern(
                name = "raw_path_uri_interpolation",
                regex = Regex("""Timber\.[ewd]\([^)]*\$(pdfPath|fileName|path|currentPath|newName|uri)""")
            ),
            NamedPattern(
                name = "raw_exception_message",
                regex = Regex("""\.message\??""")
            )
        )
    }
}
