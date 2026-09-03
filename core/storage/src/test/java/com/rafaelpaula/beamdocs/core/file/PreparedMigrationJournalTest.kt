package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PreparedMigrationJournalTest {

    private val filesDir = Files.createTempDirectory("beamdocs-migration-journal").toFile()
    private val journal = PreparedMigrationJournal(filesDir)

    @Test
    fun `keeps one entry per document and marks it committed`() {
        journal.save(migration(documentId = 7L))
        journal.save(migration(documentId = 7L, plainPdfPath = "/data/second.pdf"))
        journal.save(migration(documentId = 8L))

        journal.markCommitted(7L)

        val loaded = journal.load()
        assertEquals(listOf(7L, 8L), loaded.map { it.documentId }.sorted())
        assertEquals("/data/second.pdf", loaded.single { it.documentId == 7L }.plainPdfPath)
        assertEquals(true, loaded.single { it.documentId == 7L }.committed)
        assertEquals(false, loaded.single { it.documentId == 8L }.committed)
    }

    @Test
    fun `survives a path containing a tab, a newline and a backslash`() {
        // These are the three characters the field encoding exists for: a raw tab would split the
        // row into seven fields and a raw newline would split it into two rows, so an unescaped
        // path would silently drop a prepared migration on the next start.
        val awkward = "/data/user/0/pdf\twith\nevery\\separator.pdf"

        journal.save(migration(documentId = 3L, plainPdfPath = awkward))

        assertEquals(awkward, journal.load().single().plainPdfPath)
    }

    @Test
    fun `clearing the last entry removes the file`() {
        journal.save(migration(documentId = 1L))

        journal.clear(1L)

        assertEquals(emptyList<PreparedDocumentStorageMigration>(), journal.load())
        assertFalse(File(File(filesDir, "StorageMigrationJournal"), "prepared.tsv").exists())
    }

    @Test
    fun `skips a malformed row instead of losing the whole journal`() {
        journal.save(migration(documentId = 5L))
        val file = File(File(filesDir, "StorageMigrationJournal"), "prepared.tsv")
        file.writeText("not-a-row\n" + file.readText())

        assertEquals(listOf(5L), journal.load().map { it.documentId })
    }

    private fun migration(
        documentId: Long,
        plainPdfPath: String = "/data/plain-$documentId.pdf"
    ) = PreparedDocumentStorageMigration(
        documentId = documentId,
        committed = false,
        plainPdfPath = plainPdfPath,
        securePdfPath = "/data/secure-$documentId.bdpdf",
        plainThumbnailPath = null,
        secureThumbnailPath = "/data/secure-$documentId.bdthumb"
    )
}
