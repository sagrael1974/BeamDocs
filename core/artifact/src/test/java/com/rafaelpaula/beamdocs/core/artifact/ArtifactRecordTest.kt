package com.rafaelpaula.beamdocs.core.artifact

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtifactRecordTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")
    private val pdfRef = DocumentPdfRef(id)

    @Test
    fun `a pending record carries its owner back reference`() {
        val record = ArtifactRecord(
            ref = pdfRef,
            state = ArtifactState.MIGRATION_PENDING,
            legacyOwner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, rowId = 42L),
            updatedAtMillis = 1_000L
        )

        assertTrue(record.isPendingMigration)
        assertEquals("42", record.legacyOwner?.id)
    }

    @Test
    fun `a pending record without an owner cannot exist`() {
        assertThrows(IllegalArgumentException::class.java) {
            ArtifactRecord(pdfRef, ArtifactState.MIGRATION_PENDING, legacyOwner = null, updatedAtMillis = 1L)
        }
    }

    @Test
    fun `a materialised record cannot keep an owner`() {
        assertThrows(IllegalArgumentException::class.java) {
            ArtifactRecord(
                ref = pdfRef,
                state = ArtifactState.REGISTERED,
                legacyOwner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, rowId = 42L),
                updatedAtMillis = 1L
            )
        }
    }

    @Test
    fun `owner type and artifact kind must agree`() {
        assertThrows(IllegalArgumentException::class.java) {
            ArtifactRecord(
                ref = pdfRef,
                state = ArtifactState.MIGRATION_PENDING,
                legacyOwner = ArtifactOwner(ArtifactOwnerType.PENDING_SCAN_PDF, rowId = 7L),
                updatedAtMillis = 1L
            )
        }
    }

    @Test
    fun `every owner type resolves exactly one kind`() {
        assertEquals(
            ArtifactOwnerType.entries.size,
            ArtifactOwnerType.entries.map(ArtifactOwnerType::name).toSet().size
        )
        assertEquals(ArtifactKind.DOCUMENT_PDF, ArtifactOwnerType.DOCUMENT_PDF.kind)
        assertEquals(ArtifactKind.DOCUMENT_THUMBNAIL, ArtifactOwnerType.DOCUMENT_THUMBNAIL.kind)
        assertEquals(ArtifactKind.STAGED_PDF, ArtifactOwnerType.PENDING_SCAN_PDF.kind)
        assertEquals(ArtifactKind.DOCUMENT_TEXT_ARTIFACT, ArtifactOwnerType.DOCUMENT_OCR_LAYOUT.kind)
    }

    @Test
    fun `only staging artifacts can be expired`() {
        assertThrows(IllegalArgumentException::class.java) {
            ArtifactRecord(pdfRef, ArtifactState.EXPIRED, updatedAtMillis = 1L)
        }
        ArtifactRecord(StagedPdfRef(id), ArtifactState.EXPIRED, updatedAtMillis = 1L)
    }

    @Test
    fun `materialising drops the back reference in the same step`() {
        val pending = ArtifactRecord(
            ref = pdfRef,
            state = ArtifactState.MIGRATION_PENDING,
            legacyOwner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, rowId = 42L),
            updatedAtMillis = 1_000L
        )

        val materialised = pending.materialized(storageKey = "dpdf-test", atMillis = 2_000L)

        assertEquals(ArtifactState.REGISTERED, materialised.state)
        assertNull(materialised.legacyOwner)
        assertEquals("dpdf-test", materialised.storageKey)
        assertFalse(materialised.isPendingMigration)
        assertEquals(pending.ref, materialised.ref)
        assertEquals(2_000L, materialised.updatedAtMillis)
    }

    @Test
    fun `an owner id must be a persisted row`() {
        assertThrows(IllegalArgumentException::class.java) {
            ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, rowId = 0L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ArtifactOwner(ArtifactOwnerType.PENDING_SCAN_PDF, id = "  ")
        }
    }

    @Test
    fun `an owner id can be a string key`() {
        val owner = ArtifactOwner(ArtifactOwnerType.PENDING_SCAN_PDF, id = "session-1")

        assertEquals("session-1", owner.id)
        assertEquals(ArtifactKind.STAGED_PDF, owner.type.kind)
    }

    @Test
    fun `owner types are looked up by their persisted name`() {
        ArtifactOwnerType.entries.forEach { type ->
            assertEquals(type, ArtifactOwnerType.fromNameOrNull(type.name))
        }
        assertNull(ArtifactOwnerType.fromNameOrNull("PENDING_SCAN_SESSION"))
        assertNull(ArtifactOwnerType.fromNameOrNull(null))
    }

    @Test
    fun `a record never renders its identity`() {
        val record = ArtifactRecord(pdfRef, ArtifactState.AVAILABLE, updatedAtMillis = 1L)

        assertFalse(record.toString().contains(id.value))
    }
}
