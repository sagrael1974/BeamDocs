package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.UUID

/**
 * The orphan thumbnail store (SEC2b) lists the whole thumbnail directory, offers only exact
 * `dthumb-<uuid>.bdthumb` names written before the cutoff, and counts everything else.
 */
class FileSystemOrphanThumbnailStoreTest {

    private val root = Files.createTempDirectory("beamdocs-thumbnails").toFile()
    private val thumbnails = File(root, "SecureThumbnails").also { it.mkdirs() }
    private val deletedPaths = mutableListOf<String>()
    private val store = FileSystemOrphanThumbnailStore(
        thumbnailDir = { thumbnails },
        deleteArtifact = { path -> deletedPaths += path; File(path).delete() },
        exists = { path -> File(path).exists() }
    )

    @Test
    fun `a key-shaped thumbnail older than the cutoff is a candidate and deletes through the secure store`() {
        val id = UUID.randomUUID().toString()
        val file = thumbnail("dthumb-$id.bdthumb")

        val listing = store.list(writtenBefore = CUTOFF)

        val candidate = listing.candidates.single()
        assertEquals(id, candidate.artifactId.value)
        assertEquals("dthumb-$id", candidate.storageKey)
        assertTrue(store.delete(candidate))
        assertEquals(listOf(file.absolutePath), deletedPaths)
        assertFalse(file.exists())
    }

    @Test
    fun `a key-shaped thumbnail at or after the cutoff is young`() {
        thumbnail("dthumb-${UUID.randomUUID()}.bdthumb", lastModified = CUTOFF)

        val listing = store.list(writtenBefore = CUTOFF)

        assertTrue(listing.candidates.isEmpty())
        assertEquals(1, listing.young)
    }

    @Test
    fun `render sources, malformed ids and other kinds are not key-shaped`() {
        thumbnail("Invoice March.bdthumb")
        thumbnail("dthumb-${UUID.randomUUID().toString().uppercase()}.bdthumb")
        thumbnail("dthumb-not-a-uuid.bdthumb")
        thumbnail("dpdf-${UUID.randomUUID()}.bdthumb")
        thumbnail("dthumb-${UUID.randomUUID()}.bdpdf")

        val listing = store.list(writtenBefore = CUTOFF)

        assertTrue(listing.candidates.isEmpty())
        assertEquals(5, listing.notKeyShaped)
    }

    @Test
    fun `an interrupted copy is temporary, never a candidate`() {
        thumbnail("dthumb-${UUID.randomUUID()}.bdthumb.${UUID.randomUUID()}.tmp")

        val listing = store.list(writtenBefore = CUTOFF)

        assertTrue(listing.candidates.isEmpty())
        assertEquals(1, listing.temporary)
    }

    @Test
    fun `directories and files outside the thumbnail directory are not seen`() {
        File(thumbnails, "dthumb-${UUID.randomUUID()}.bdthumb").mkdirs()
        File(root, "dthumb-${UUID.randomUUID()}.bdthumb").also {
            it.writeText("x")
            it.setLastModified(CUTOFF - 1_000L)
        }

        val listing = store.list(writtenBefore = CUTOFF)

        assertTrue(listing.candidates.isEmpty())
        assertEquals(0, listing.young + listing.notKeyShaped + listing.temporary)
    }

    /** The listing is not bounded: the sweep's limit is on deletions. */
    @Test
    fun `every candidate is listed`() {
        repeat(40) { thumbnail("dthumb-${UUID.randomUUID()}.bdthumb") }

        assertEquals(40, store.list(writtenBefore = CUTOFF).candidates.size)
    }

    @Test
    fun `a deletion that leaves the file behind is not confirmed`() {
        val keeping = FileSystemOrphanThumbnailStore(
            thumbnailDir = { thumbnails },
            deleteArtifact = {},
            exists = { path -> File(path).exists() }
        )
        val file = thumbnail("dthumb-${UUID.randomUUID()}.bdthumb")

        assertFalse(keeping.delete(keeping.list(writtenBefore = CUTOFF).candidates.single()))
        assertTrue(file.exists())
    }

    @Test
    fun `a missing directory lists nothing`() {
        thumbnails.deleteRecursively()

        val listing = store.list(writtenBefore = CUTOFF)

        assertTrue(listing.candidates.isEmpty())
    }

    @Test
    fun `toString carries no path or id`() {
        val id = UUID.randomUUID().toString()
        thumbnail("dthumb-$id.bdthumb")

        val listing = store.list(writtenBefore = CUTOFF)

        assertFalse(listing.toString().contains(id))
        assertFalse(listing.candidates.single().toString().contains(id))
    }

    private fun thumbnail(name: String, lastModified: Long = CUTOFF - 1_000L): File =
        File(thumbnails, name).also {
            it.writeText("cipher")
            it.setLastModified(lastModified)
        }

    private companion object {
        const val CUTOFF = 1_700_000_000_000L
    }
}
