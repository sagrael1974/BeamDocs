package com.rafaelpaula.beamdocs.backup.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * BK1: the preserved-archive directory, its README SHA table and [PreservedBdbakArchive] name the
 * same files, and every file still has the bytes its README row records. A new archive without a
 * README row or registry entry, or a README hash that no longer matches the file, fails here.
 *
 * That a file was really written by the commit its README names is not checkable from the bytes;
 * it stays a manual review step, which the README says.
 */
class PreservedBdbakDirectoryGuardTest {
    /** The source directory, not the classpath copy, so a stale build output cannot hide a file. */
    private val directory = File("src/test/resources/${PreservedBdbakArchive.DIRECTORY}")

    @Test
    fun theDirectoryTheReadmeAndTheRegistryNameExactlyTheSameArchives() {
        val files = archiveFiles().map { it.name }.toSortedSet()
        val readmeRows = readmeShaRows()
        assertEquals("one README SHA row per archive", readmeRows.size, readmeRows.map { it.first }.toSet().size)
        val readme = readmeRows.map { it.first }.toSortedSet()
        val registry = PreservedBdbakArchive.entries.map { it.fileName }.toSortedSet()

        assertEquals("directory vs README SHA table", files, readme)
        assertEquals("directory vs PreservedBdbakArchive", files, registry)
    }

    @Test
    fun everyArchiveHashesToItsReadmeSha() {
        val shaByName = readmeShaRows().toMap()
        archiveFiles().forEach { file ->
            assertEquals("${file.name} against its README row", shaByName[file.name], sha256(file.readBytes()))
        }
        PreservedBdbakArchive.entries.forEach { archive ->
            assertEquals("${archive.fileName}: registry and README agree", shaByName[archive.fileName], archive.archiveSha256)
        }
    }

    private fun archiveFiles(): List<File> {
        assertTrue("missing ${directory.absolutePath}", directory.isDirectory)
        val files = directory.listFiles { file -> file.isFile && file.name.endsWith(".bdbak") }.orEmpty().toList()
        assertTrue("no preserved archive found in ${directory.absolutePath}", files.isNotEmpty())
        return files
    }

    /** Rows of the README table whose second column is a SHA-256: `| `name.bdbak` | `sha` | ... |`. */
    private fun readmeShaRows(): List<Pair<String, String>> {
        val readme = File(directory, "README.md")
        assertTrue("missing ${readme.absolutePath}", readme.isFile)
        val rows = readme.readLines().mapNotNull { line -> SHA_ROW.find(line)?.destructured?.let { (name, sha) -> name to sha } }
        assertTrue("the README has no SHA rows", rows.isNotEmpty())
        return rows
    }

    private companion object {
        val SHA_ROW = Regex("""^\|\s*`([^`]+\.bdbak)`\s*\|\s*`([0-9a-f]{64})`\s*\|""")

        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
