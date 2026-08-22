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
        assertTrue(contract.contains("\"signature_key\": \"${DocumentTypeModelConfig.SIGNATURE_KEY}\""))
        assertTrue(contract.contains("\"input_tensor_name\": \"${DocumentTypeModelConfig.INPUT_TENSOR_NAME}\""))
        assertTrue(contract.contains("\"output_tensor_name\": \"${DocumentTypeModelConfig.OUTPUT_TENSOR_NAME}\""))
        DocumentTypeModelConfig.labels.forEach { label ->
            assertTrue("Contract should include ${label.name}", contract.contains("\"${label.name}\""))
        }
    }

    @Test
    fun `model asset should be packaged from debug assets without training artifacts`() {
        val asset = repoRoot().resolve("app/src/debug/assets").resolve(DocumentTypeModelConfig.ASSET_PATH)
        val assetsRoot = repoRoot().resolve("app/src/debug/assets")
        val mainAsset = repoRoot().resolve("app/src/main/assets").resolve(DocumentTypeModelConfig.ASSET_PATH)

        assertTrue("Model asset missing: $asset", Files.exists(asset))
        assertFalse("Release/main should not package the shadow model asset", Files.exists(mainAsset))
        assertFalse(Files.exists(assetsRoot.resolve("document_type_v1_metrics.json")))
        assertFalse(Files.exists(assetsRoot.resolve("document_type_v1_train_features.csv")))
        assertFalse(Files.exists(assetsRoot.resolve("document_type_v1_train_manifest.csv")))
    }

    @Test
    fun `shadow model runtime should be debug only without legacy TensorFlow Lite dependency`() {
        val versions = readUtf8(repoRoot().resolve("gradle/libs.versions.toml")).lowercase()
        val build = readUtf8(repoRoot().resolve("app/build.gradle.kts")).lowercase()

        assertTrue(versions.contains("com.google.ai.edge.litert"))
        assertTrue(versions.contains("litert = \"1.4.2\""))
        assertTrue(build.contains("debugimplementation(libs.litert)"))
        assertFalse(Regex("""(?m)^\s*implementation\(libs\.litert\)""").containsMatchIn(build))
        assertFalse(build.contains("tensorflow-lite"))
        assertFalse(build.contains("org.tensorflow:tensorflow-lite"))
    }

    private fun repoRoot() =
        Paths.get("").toAbsolutePath().normalize().let { cwd ->
            if (cwd.fileName.toString() == "app") cwd.parent else cwd
        }

    private fun readUtf8(path: java.nio.file.Path): String =
        String(Files.readAllBytes(path), StandardCharsets.UTF_8)
}
