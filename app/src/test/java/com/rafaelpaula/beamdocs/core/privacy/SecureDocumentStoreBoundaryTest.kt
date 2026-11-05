package com.rafaelpaula.beamdocs.core.privacy

import com.rafaelpaula.beamdocs.architecture.ProductionSourceCorpus
import org.junit.Assert.assertTrue
import org.junit.Test

class SecureDocumentStoreBoundaryTest {

    @Test
    fun `pdf storage writes go through secure document store boundary`() {
        val directCallPattern = Regex(
            """pdfFileManager\.(savePdf|generateThumbnail|deleteFile|renameFile|createDocumentFile|validatePdfFile)\("""
        )
        val sources = ProductionSourceCorpus.files().associateBy { file ->
            file.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath
        }
        assertTrue(
            "The allowed store must exist where the guard looks, allowed=$ALLOWED",
            ALLOWED.all { it in sources }
        )

        val violations = sources
            .filterKeys { relativePath -> relativePath !in ALLOWED }
            .filterValues { file -> directCallPattern.containsMatchIn(file.readText()) }
            .keys
            .sorted()

        assertTrue(
            "PDF storage writes must go through SecureDocumentStore, violations=$violations",
            violations.isEmpty()
        )
    }

    private companion object {
        val ALLOWED = setOf(
            "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt"
        )
    }
}
