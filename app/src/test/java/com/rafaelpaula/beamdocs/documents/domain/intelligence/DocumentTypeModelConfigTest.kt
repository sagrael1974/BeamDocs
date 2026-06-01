package com.rafaelpaula.beamdocs.documents.domain.intelligence

import org.junit.Assert.assertEquals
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
}
