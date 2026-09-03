package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

class LegacyDeletionTargetPolicyTest {

    private val root = Files.createTempDirectory("beamdocs-legacy-roots").toFile()
    private val documents = File(root, "Documents").also { it.mkdirs() }
    private val thumbnails = File(root, "Thumbnails").also { it.mkdirs() }
    private val outside = File(root, "Outside").also { it.mkdirs() }
    private val policy = LegacyDeletionTargetPolicy(
        FakeLayout(legacyRoots = listOf(documents, thumbnails), payloadDir = File(root, "Intents"))
    )

    @Test
    fun `accepts a regular file under a legacy root`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("x") }

        assertEquals(pdf.canonicalFile, policy.canonicalTargetOf(pdf.absolutePath))
    }

    @Test
    fun `accepts a path under a root that no longer exists`() {
        // The file may already be gone; recovery has to be able to close such an intent.
        val pdf = File(documents, "already-deleted.pdf")

        assertEquals(pdf.canonicalFile, policy.canonicalTargetOf(pdf.absolutePath))
    }

    @Test
    fun `file scheme and aliases canonicalize to one target`() {
        val pdf = File(documents, "scan.pdf").also { it.writeText("x") }
        val expected = pdf.canonicalFile

        assertEquals(expected, policy.canonicalTargetOf("file://" + pdf.absolutePath))
        assertEquals(expected, policy.canonicalTargetOf(documents.absolutePath + "/./scan.pdf"))
        assertEquals(
            expected,
            policy.canonicalTargetOf(documents.absolutePath + "/sub/../scan.pdf")
        )
    }

    @Test
    fun `rejects a content uri`() {
        assertNull(policy.canonicalTargetOf("content://media/external/file/42"))
    }

    @Test
    fun `rejects a path outside every root`() {
        val stray = File(outside, "scan.pdf").also { it.writeText("x") }

        assertNull(policy.canonicalTargetOf(stray.absolutePath))
    }

    @Test
    fun `rejects an escape through parent traversal`() {
        val stray = File(outside, "scan.pdf").also { it.writeText("x") }

        assertNull(policy.canonicalTargetOf(documents.absolutePath + "/../Outside/scan.pdf"))
        assertNotNull(stray)
    }

    @Test
    fun `rejects a directory`() {
        val nested = File(documents, "nested").also { it.mkdirs() }

        assertNull(policy.canonicalTargetOf(nested.absolutePath))
    }

    @Test
    fun `rejects the root itself`() {
        assertNull(policy.canonicalTargetOf(documents.absolutePath))
    }

    @Test
    fun `rejects a blank locator`() {
        assertNull(policy.canonicalTargetOf(""))
        assertNull(policy.canonicalTargetOf("   "))
    }

    @Test
    fun `rejects a symlink that escapes its root`() {
        val stray = File(outside, "secret.pdf").also { it.writeText("x") }
        val link = File(documents, "link.pdf")
        val created = runCatching {
            Files.createSymbolicLink(link.toPath(), stray.canonicalFile.toPath())
        }.isSuccess
        // Creating symlinks needs privileges on some hosts; skip rather than fail spuriously.
        if (!created) return

        assertNull(policy.canonicalTargetOf(link.absolutePath))
    }
}

internal class FakeLayout(
    private val legacyRoots: List<File>,
    private val payloadDir: File,
    private val textArtifactDir: File = File(payloadDir.parentFile, "SecureTextArtifacts")
) : LegacyDeletionStorageLayout {
    override fun legacyRoots(): List<File> = legacyRoots
    override fun payloadDir(): File = payloadDir
    override fun textArtifactDir(): File = textArtifactDir
}
