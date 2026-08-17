package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtifactRegistryMapperTest {

    private val id = ArtifactId("3f1a6b2c-9d4e-4a7b-8c1d-0e2f3a4b5c6d")

    @Test
    fun `a pending row round trips through the registry columns`() {
        val record = ArtifactRecord(
            ref = DocumentPdfRef(id),
            state = ArtifactState.MIGRATION_PENDING,
            legacyOwner = ArtifactOwner(ArtifactOwnerType.DOCUMENT_PDF, rowId = 42L),
            updatedAtMillis = 1_000L
        )

        val entity = record.toEntity()

        assertEquals("dpdf", entity.kind)
        assertEquals("MIGRATION_PENDING", entity.state)
        assertEquals("DOCUMENT_PDF", entity.ownerType)
        assertEquals("42", entity.ownerId)
        assertEquals(record, entity.toRecordOrNull())
    }

    @Test
    fun `a materialised row keeps no back reference`() {
        val entity = ArtifactRecord(
            ref = DocumentPdfRef(id),
            state = ArtifactState.REGISTERED,
            updatedAtMillis = 2_000L
        ).toEntity()

        assertNull(entity.ownerType)
        assertNull(entity.ownerId)
        assertNull(entity.toRecordOrNull()?.legacyOwner)
    }

    @Test
    fun `an unreadable identity kind or state is dropped rather than guessed`() {
        assertNull(entity(artifactId = "not-a-uuid").toRecordOrNull())
        assertNull(entity(kind = "dunno").toRecordOrNull())
        assertNull(entity(state = "HALF_WRITTEN").toRecordOrNull())
        assertNull(entity(ownerType = "PENDING_SCAN_SESSION").toRecordOrNull())
    }

    @Test
    fun `a half written back reference is dropped`() {
        assertNull(entity(ownerType = "DOCUMENT_PDF", ownerId = null).toRecordOrNull())
        assertNull(entity(ownerType = null, ownerId = "42").toRecordOrNull())
        assertNull(entity(ownerType = "DOCUMENT_PDF", ownerId = " ").toRecordOrNull())
    }

    @Test
    fun `a row that breaks a record invariant is dropped`() {
        // Registered rows never carry an owner, and the owner's kind must match the ref's.
        assertNull(entity(state = "REGISTERED").toRecordOrNull())
        assertNull(entity(ownerType = "PENDING_SCAN_PDF").toRecordOrNull())
    }

    private fun entity(
        artifactId: String = id.value,
        kind: String = "dpdf",
        state: String = "MIGRATION_PENDING",
        ownerType: String? = "DOCUMENT_PDF",
        ownerId: String? = "42"
    ) = ArtifactRegistryEntity(
        artifactId = artifactId,
        kind = kind,
        state = state,
        ownerType = ownerType,
        ownerId = ownerId,
        updatedAt = 1_000L
    )
}
