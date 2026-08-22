package com.rafaelpaula.beamdocs.core.privacy

import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class SecureDocumentStoreBoundaryTest {
    private val projectRoot: Path = findProjectRoot()

    @Test
    fun `pdf storage writes go through secure document store boundary`() {
        val directCallPattern = Regex(
            """pdfFileManager\.(savePdf|generateThumbnail|deleteFile|renameFile|createDocumentFile|validatePdfFile)\("""
        )
        val allowed = setOf(
            "app/src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt",
            "app/src/main/java/com/rafaelpaula/beamdocs/core/file/LegacySecureDocumentStore.kt"
        )
        val pathStream = Files.walk(projectRoot.resolve("app/src/main/java"))
        val violations = try {
            pathStream.iterator().asSequence()
                .filter { path -> path.toString().endsWith(".kt") }
                .mapNotNull { path ->
                    val relativePath = projectRoot.relativize(path).toString().replace('\\', '/')
                    if (relativePath in allowed) return@mapNotNull null
                    val text = path.toFile().readText()
                    relativePath.takeIf { directCallPattern.containsMatchIn(text) }
                }
                .toList()
        } finally {
            pathStream.close()
        }

        assertTrue(
            "PDF storage writes must go through SecureDocumentStore, violations=$violations",
            violations.isEmpty()
        )
    }

    private fun findProjectRoot(): Path {
        var current = Paths.get("").toAbsolutePath()
        while (current.parent != null) {
            if (current.resolve("settings.gradle.kts").toFile().exists()) {
                return current
            }
            current = current.parent
        }
        error("Unable to locate BeamDocs project root")
    }
}
