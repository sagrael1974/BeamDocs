package com.rafaelpaula.beamdocs.documents.domain.intelligence

import java.nio.file.Files
import java.nio.file.Paths
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTypeModelConfigTest {

    @Test
    fun `model label contract should cover every document type once`() {
        assertEquals(DocumentType.entries.size, DocumentTypeModelConfig.labels.distinct().size)
        assertEquals(DocumentType.entries.toSet(), DocumentTypeModelConfig.labels.toSet())
    }

    @Test
    fun `model asset should use tflite path under models`() {
        assertTrue(DocumentTypeModelConfig.ASSET_PATH.startsWith("models/"))
        assertTrue(DocumentTypeModelConfig.ASSET_PATH.endsWith(".tflite"))
    }

    @Test
    fun `feature contract should be versioned with stable length`() {
        assertEquals("document_type_v1_features", DocumentTypeModelConfig.FEATURE_VERSION)
        assertEquals(60, DocumentTypeModelConfig.FEATURE_LENGTH)
    }

    @Test
    fun `generated model contract should mirror Kotlin config`() {
        val contract = readUtf8(repoRoot().resolve("ml/document_type_v1/document_type_v1_contract.json"))

        assertTrue(contract.contains("\"model_version\": \"${DocumentTypeModelConfig.MODEL_VERSION}\""))
        assertTrue(contract.contains("\"feature_version\": \"${DocumentTypeModelConfig.FEATURE_VERSION}\""))
        assertTrue(contract.contains("\"feature_length\": ${DocumentTypeModelConfig.FEATURE_LENGTH}"))
        DocumentTypeModelConfig.labels.forEach { label ->
            assertTrue("Contract should include ${label.name}", contract.contains("\"${label.name}\""))
        }
    }

    @Test
    fun `model asset should be packaged from main assets without training artifacts`() {
        val asset = repoRoot().resolve("app/src/main/assets").resolve(DocumentTypeModelConfig.ASSET_PATH)
        val assetsRoot = repoRoot().resolve("app/src/main/assets")

        assertTrue("Model asset missing: $asset", Files.exists(asset))
        assertFalse(Files.exists(assetsRoot.resolve("document_type_v1_metrics.json")))
        assertFalse(Files.exists(assetsRoot.resolve("document_type_v1_train_features.csv")))
        assertFalse(Files.exists(assetsRoot.resolve("document_type_v1_train_manifest.csv")))
    }

    @Test
    fun `slice b should not add Android model runtime dependency`() {
        val versions = readUtf8(repoRoot().resolve("gradle/libs.versions.toml")).lowercase()
        val build = readUtf8(repoRoot().resolve("app/build.gradle.kts")).lowercase()

        assertFalse(versions.contains("tensorflow-lite"))
        assertFalse(versions.contains("litert"))
        assertFalse(build.contains("tensorflow-lite"))
        assertFalse(build.contains("litert"))
    }

    private fun repoRoot() =
        Paths.get("").toAbsolutePath().normalize().let { cwd ->
            if (cwd.fileName.toString() == "app") cwd.parent else cwd
        }

    private fun readUtf8(path: java.nio.file.Path): String =
        String(Files.readAllBytes(path), StandardCharsets.UTF_8)
}
