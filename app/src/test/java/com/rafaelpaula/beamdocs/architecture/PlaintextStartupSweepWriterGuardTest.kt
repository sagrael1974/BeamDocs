package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertTrue
import org.junit.Test

class PlaintextStartupSweepWriterGuardTest {
    @Test
    fun `the old plaintext PDF rename path gains no production callers`() {
        val callers = ProductionSourceCorpus.models.flatMap { it.memberUsages }.filter { usage ->
            usage.name == "renamePdf" ||
                (usage.name == "renameFile" && !usage.isStorePlaintextRename())
        }
        assertTrue("Old PDF mtimes are unsafe to move into Documents: ${callers.locations()}", callers.isEmpty())
    }

    @Test
    fun `plaintext PDF and JPEG writers do not publish old file timestamps`() {
        val writers = ProductionSourceCorpus.models.filter { model ->
            model.sourceKey.substringAfterLast('/') in writerFiles ||
                model.memberUsages.any { it.name in allocationEntries }
        }
        val unexpected = writers.flatMap { model ->
            model.memberUsages.filter { usage ->
                usage.name in timestampOperations && usage.isInPlaintextWriter()
            }
        }

        // Named imports, including aliases, can otherwise hide the operation's name at the call site.
        val importedOperations = writers.flatMap { model ->
            model.imports.filter { it.substringAfterLast('.') in timestampOperations }
                .map { "${model.sourceKey}: import $it" }
        }
        val copiedAttributes = writers.flatMap { model ->
            val source = ProductionSourceCorpus.rootDir.resolve(model.sourceKey).readText()
            if ("COPY_ATTRIBUTES" !in source) return@flatMap emptyList()
            KotlinSourceAnalyzer.nameReferences(model.sourceKey, source, "COPY_ATTRIBUTES")
                .map { "${model.sourceKey}:$it: COPY_ATTRIBUTES" }
        }

        val violations = unexpected.locations() + importedOperations + copiedAttributes
        assertTrue(
            "Plaintext writers must give outputs fresh mtimes for the startup sweep:\n" +
                violations.joinToString("\n"),
            violations.isEmpty()
        )
    }

    private fun MemberUsage.isStorePlaintextRename(): Boolean =
        sourceKey == "${STORAGE}EncryptedSecureDocumentStore.kt" &&
            enclosingFunction == "renamePdf" && receiver == "pdfFileManager" && !isCallableReference

    private fun MemberUsage.isInPlaintextWriter(): Boolean = when (sourceKey) {
        "${STORAGE}EncryptedSecureDocumentStore.kt" ->
            enclosingFunction in setOf("savePdf", "generateThumbnail", "createDocumentFile")
        "${STORAGE}PdfFileManager.kt" ->
            enclosingFunction != "renameFile" || name != "renameTo" || receiver != "currentFile" || isCallableReference
        "${STORAGE}PdfA4Normalizer.kt" ->
            // Publishes the freshly rendered and validated temp of this normalization.
            enclosingFunction != "moveTempOutput" || name != "renameTo" || receiver != "tempFile" || isCallableReference
        else -> true
    }

    private fun List<MemberUsage>.locations(): List<String> = map { "${it.sourceKey}:${it.line}: ${it.name}" }

    private companion object {
        const val STORAGE = "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/"

        val allocationEntries = setOf("createDocumentFile", "createThumbnailFile")
        val writerFiles = setOf(
            "PdfFileManager.kt",
            "PendingScanArtifactPipeline.kt",
            "PdfA4Normalizer.kt",
            "PdfCleanupRenderer.kt",
            "SigningStrategy.kt",
            "OverlaySigningStrategy.kt",
            "RasterSigningStrategy.kt"
        )

        val timestampOperations = setOf(
            "setLastModified", "setLastModifiedTime", "setTimes", "setAttribute",
            "renameTo", "rename", "move", "moveTo", "createLink", "link", "utimensat"
        )
    }
}
