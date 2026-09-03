package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The orphan text-artifact sweep may only ever touch a regular file, in its own directory, whose
 * name parses exactly. Everything here is one of those four rules.
 */
class FileSystemOrphanTextArtifactStoreTest {

    private val root = Files.createTempDirectory("beamdocs-text-artifacts").toFile()
    private val textArtifacts = File(root, "SecureTextArtifacts").also { it.mkdirs() }
    private val layout = FakeLayout(
        legacyRoots = listOf(File(root, "Documents").also { it.mkdirs() }),
        payloadDir = File(root, "LegacyDeletionIntents"),
        textArtifactDir = textArtifacts
    )
    private val store = FileSystemOrphanTextArtifactStore(layout)

    @Test
    fun `a named artifact older than the cutoff is a candidate`() {
        val file = artifact("document_7_ocr_layout.bdtxt")

        val candidates = store.candidates(writtenBefore = CUTOFF, limit = 10)

        assertEquals(listOf(7L), candidates.map { it.documentId })
        assertTrue(store.delete(candidates.single()))
        assertFalse(file.exists())
    }

    /** The window between writing an artifact and the row that will own it. */
    @Test
    fun `an artifact younger than the cutoff is left alone`() {
        artifact("document_7_ocr_layout.bdtxt", age = false)

        assertTrue(store.candidates(writtenBefore = CUTOFF, limit = 10).isEmpty())
    }

    @Test
    fun `a directory is never a candidate`() {
        File(textArtifacts, "document_7_ocr_layout.bdtxt").mkdirs()

        assertTrue(store.candidates(writtenBefore = CUTOFF, limit = 10).isEmpty())
    }

    @Test
    fun `nothing outside the text artifact directory is seen at all`() {
        val elsewhere = File(root, "Documents")
        File(elsewhere, "document_7_ocr_layout.bdtxt").also {
            it.writeText("x")
            it.setLastModified(CUTOFF - 1_000L)
        }

        assertTrue(store.candidates(writtenBefore = CUTOFF, limit = 10).isEmpty())
    }

    @Test
    fun `the batch limit is honoured`() {
        artifact("document_1_ocr_layout.bdtxt")
        artifact("document_2_ocr_layout.bdtxt")
        artifact("document_3_ocr_layout.bdtxt")

        assertEquals(2, store.candidates(writtenBefore = CUTOFF, limit = 2).size)
        assertTrue(store.candidates(writtenBefore = CUTOFF, limit = 0).isEmpty())
    }

    @Test
    fun `a missing directory yields nothing rather than failing`() {
        textArtifacts.deleteRecursively()

        assertTrue(store.candidates(writtenBefore = CUTOFF, limit = 10).isEmpty())
    }

    @Test
    fun `a name the app did not write is not ours to delete`() {
        listOf(
            "notes.txt",
            "document_7_ocr_layout.txt",
            "backup_7_ocr_layout.bdtxt",
            "document__ocr_layout.bdtxt",
            "document_seven_ocr_layout.bdtxt",
            "document_-7_ocr_layout.bdtxt",
            "document_7.bdtxt",
        ).forEach { name -> artifact(name) }

        assertTrue(store.candidates(writtenBefore = CUTOFF, limit = 20).isEmpty())
    }

    @Test
    fun `documentIdOf reads the id a save would have written`() {
        assertEquals(7L, SecureTextArtifactNaming.documentIdOf("document_7_ocr_layout.bdtxt"))
        // getUniqueName may append a suffix; the id is still the digits before the first underscore.
        assertEquals(7L, SecureTextArtifactNaming.documentIdOf("document_7_ocr_layout(1).bdtxt"))
        assertNull(SecureTextArtifactNaming.documentIdOf("document_99999999999999999999_x.bdtxt"))
    }

    @Test
    fun `a candidate never carries its path into a log line`() {
        artifact("document_7_ocr_layout.bdtxt")

        val rendered = store.candidates(writtenBefore = CUTOFF, limit = 10).single().toString()

        assertFalse(rendered.contains("ocr_layout"))
        assertFalse(rendered.contains(textArtifacts.name))
        assertTrue(rendered.contains("7"))
    }

    private fun artifact(name: String, age: Boolean = true): File =
        File(textArtifacts, name).also {
            it.writeText("cipher")
            if (age) assertTrue(it.setLastModified(CUTOFF - 1_000L))
        }

    private companion object {
        val CUTOFF = System.currentTimeMillis() - 60_000L
    }
}
