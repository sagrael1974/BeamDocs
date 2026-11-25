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
    private val layout = FakeLayout(textArtifactDir = textArtifacts)
    private val store = FileSystemOrphanTextArtifactStore(layout)

    @Test
    fun `a named artifact older than the cutoff is a candidate`() {
        val file = artifact("document_7_ocr_layout.bdtxt")

        val candidates = store.candidates(writtenBefore = CUTOFF)

        assertEquals(listOf(7L), candidates.map { it.documentId })
        assertTrue(store.delete(candidates.single()))
        assertFalse(file.exists())
    }

    /** The window between writing an artifact and the row that will own it. */
    @Test
    fun `an artifact younger than the cutoff is left alone`() {
        artifact("document_7_ocr_layout.bdtxt", age = false)

        assertTrue(store.candidates(writtenBefore = CUTOFF).isEmpty())
    }

    @Test
    fun `a directory is never a candidate`() {
        File(textArtifacts, "document_7_ocr_layout.bdtxt").mkdirs()

        assertTrue(store.candidates(writtenBefore = CUTOFF).isEmpty())
    }

    @Test
    fun `nothing outside the text artifact directory is seen at all`() {
        val elsewhere = File(root, "Documents").also { it.mkdirs() }
        File(elsewhere, "document_7_ocr_layout.bdtxt").also {
            it.writeText("x")
            it.setLastModified(CUTOFF - 1_000L)
        }

        assertTrue(store.candidates(writtenBefore = CUTOFF).isEmpty())
    }

    /** SEC2j: the caller bounds its deletion attempts, so the listing never hides a file. */
    @Test
    fun `every old artifact is listed, however many there are`() {
        (1..40).forEach { id -> artifact("document_${id}_ocr_layout.bdtxt") }

        assertEquals((1L..40L).toSet(), store.candidates(writtenBefore = CUTOFF).map { it.documentId }.toSet())
    }

    @Test
    fun `only the three OCR result kinds, bare or suffixed, are OCR results`() {
        listOf(
            "document_7_ocr_layout.bdtxt",
            "document_7_ocr_text_snapshot.bdtxt",
            "document_7_ocr_quality_summary.bdtxt",
            "document_7_ocr_layout (1).bdtxt",
            "document_7_ocr_text_snapshot (12).bdtxt",
        ).forEach { name -> assertTrue(name, SecureTextArtifactNaming.isOcrResult(name)) }
        listOf(
            "document_7_ocr_derived_entities.bdtxt",
            "document_7_ocr_derived_segments (1).bdtxt",
            "document_7_ocr_derived_smart_summary.bdtxt",
            "document_7_ocr_layout(1).bdtxt",
            "document_7_ocr_layout (0).bdtxt",
            "document_7_ocr_layout (x).bdtxt",
            "document_7_ocr_layout_extra.bdtxt",
            "document_7_ocr_layout.txt",
            "dtext-0f1e2d3c.bdtxt",
            "editing-elements.bdtxt",
            "document_x_ocr_layout.bdtxt",
        ).forEach { name -> assertFalse(name, SecureTextArtifactNaming.isOcrResult(name)) }
    }

    @Test
    fun `a candidate is named only by a value resolving to its own canonical path`() {
        artifact("document_7_ocr_layout.bdtxt")
        val candidate = store.candidates(writtenBefore = CUTOFF).single()
        val sameFileOtherSpelling = File(File(textArtifacts, "."), "document_7_ocr_layout.bdtxt").absolutePath

        assertTrue(candidate.isNamedByAny(listOf(sameFileOtherSpelling)))
        assertFalse(candidate.isNamedByAny(listOf(File(textArtifacts, "document_7_ocr_layout (1).bdtxt").absolutePath)))
        assertFalse("inline text names no file", candidate.isNamedByAny(listOf("""{"text":"inline"}""")))
        assertFalse(candidate.isNamedByAny(emptyList()))
    }

    @Test
    fun `a missing directory yields nothing rather than failing`() {
        textArtifacts.deleteRecursively()

        assertTrue(store.candidates(writtenBefore = CUTOFF).isEmpty())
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

        assertTrue(store.candidates(writtenBefore = CUTOFF).isEmpty())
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

        val rendered = store.candidates(writtenBefore = CUTOFF).single().toString()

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
