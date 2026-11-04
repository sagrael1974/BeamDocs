package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * D1b: the derived-cache retirement may touch every derived-cache file, a living document's
 * included, and nothing else: no canonical OCR kind, no name the app did not write, nothing outside
 * the text-artifact directory.
 */
class FileSystemRetiredOcrCacheArtifactStoreTest {

    private val root = Files.createTempDirectory("beamdocs-retired-cache").toFile()
    private val textArtifacts = File(root, "SecureTextArtifacts").also { it.mkdirs() }
    private val layout = FakeLayout(
        legacyRoots = listOf(File(root, "Documents").also { it.mkdirs() }),
        payloadDir = File(root, "LegacyDeletionIntents"),
        textArtifactDir = textArtifacts
    )
    private val store = FileSystemRetiredOcrCacheArtifactStore(layout)

    @Test
    fun `every derived kind is a candidate and goes on delete`() {
        val derived = listOf(
            artifact("document_7_ocr_derived_entities.bdtxt"),
            artifact("document_7_ocr_derived_segments.bdtxt"),
            artifact("document_7_ocr_derived_smart_summary.bdtxt"),
            artifact("document_7_ocr_derived_entities (1).bdtxt")
        )

        val candidates = store.candidates()

        assertEquals(4, candidates.size)
        candidates.forEach { assertTrue(store.delete(it)) }
        assertTrue(derived.none(File::exists))
    }

    @Test
    fun `the canonical OCR kinds are never candidates`() {
        val canonical = listOf(
            artifact("document_7_ocr_layout.bdtxt"),
            artifact("document_7_ocr_text_snapshot.bdtxt"),
            artifact("document_7_ocr_quality_summary.bdtxt"),
            artifact("document_7_ocr_layout (1).bdtxt")
        )

        assertTrue(store.candidates().isEmpty())
        assertTrue(canonical.all(File::exists))
    }

    /** The filter runs before any batch is taken, so canonical files cannot crowd a batch out. */
    @Test
    fun `canonical files do not hide a derived one`() {
        (1..200).forEach { id -> artifact("document_${id}_ocr_layout.bdtxt") }
        artifact("document_201_ocr_derived_entities.bdtxt")

        assertEquals(1, store.candidates().size)
    }

    @Test
    fun `the rule follows the derived kinds of the enum and no other`() {
        SecureTextArtifactKind.entries.forEach { kind ->
            val name = "document_7_${kind.name.lowercase()}.${SecureTextArtifactNaming.EXTENSION}"
            assertEquals(name, kind.name.startsWith("OCR_DERIVED_"), SecureTextArtifactNaming.isOcrDerivedCache(name))
        }
    }

    @Test
    fun `a name the app did not write is not a candidate`() {
        listOf(
            "notes.txt",
            "document_7_ocr_derived_entities.txt",
            "backup_7_ocr_derived_entities.bdtxt",
            "document__ocr_derived_entities.bdtxt",
            "document_seven_ocr_derived_entities.bdtxt",
            "document_7.bdtxt",
            "document_7_ocr_derived.bdtxt",
        ).forEach { name -> artifact(name) }

        assertTrue(store.candidates().isEmpty())
    }

    /** The predicate holds on its own, not only behind the store's id parse. */
    @Test
    fun `the predicate refuses a name whose document id does not parse`() {
        listOf(
            "document_seven_ocr_derived_entities.bdtxt",
            "document__ocr_derived_entities.bdtxt",
            "document_7_ocr_derived_entities.txt",
        ).forEach { name -> assertFalse(name, SecureTextArtifactNaming.isOcrDerivedCache(name)) }
    }

    @Test
    fun `a directory or a file elsewhere is never a candidate`() {
        File(textArtifacts, "document_7_ocr_derived_entities.bdtxt").mkdirs()
        File(root, "Documents/document_8_ocr_derived_entities.bdtxt").writeText("x")

        assertTrue(store.candidates().isEmpty())
    }

    @Test
    fun `a missing directory yields nothing rather than failing`() {
        textArtifacts.deleteRecursively()

        assertTrue(store.candidates().isEmpty())
    }

    @Test
    fun `a file already gone counts as deleted`() {
        val file = artifact("document_7_ocr_derived_entities.bdtxt")
        val candidate = store.candidates().single()
        assertTrue(file.delete())

        assertTrue(store.delete(candidate))
    }

    @Test
    fun `a candidate never carries its name into a log line`() {
        artifact("document_7_ocr_derived_entities.bdtxt")

        val rendered = store.candidates().single().toString()

        assertFalse(rendered.contains("ocr_derived"))
        assertFalse(rendered.contains("7"))
        assertFalse(rendered.contains(textArtifacts.name))
    }

    private fun artifact(name: String): File =
        File(textArtifacts, name).also { it.writeText("cipher") }
}
