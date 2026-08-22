package com.rafaelpaula.beamdocs.documents.domain.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentCreationPolicyTest {

    @Test
    fun `free capacity allows the sixtieth committed document`() {
        assertTrue(
            DocumentCreationPolicy.allowsCreation(
                committedDocumentCount = 59,
                limit = DocumentCreationLimit.Free(60)
            )
        )
    }

    @Test
    fun `free capacity rejects document creation after sixty committed documents`() {
        assertFalse(
            DocumentCreationPolicy.allowsCreation(
                committedDocumentCount = 60,
                limit = DocumentCreationLimit.Free(60)
            )
        )
    }

    @Test
    fun `unlimited capacity always allows document creation`() {
        assertTrue(
            DocumentCreationPolicy.allowsCreation(
                committedDocumentCount = Int.MAX_VALUE,
                limit = DocumentCreationLimit.Unlimited
            )
        )
    }
}
