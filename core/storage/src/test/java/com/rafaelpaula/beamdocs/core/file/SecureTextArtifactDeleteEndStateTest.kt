package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import kotlin.time.TimeSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.whenever
import java.io.File
import java.io.IOException
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * SEC2j: [SecureDocumentStore.deleteTextArtifact] answers the end state, as `deleteArtifact` does
 * since SEC2c, and a failed write of the file itself reports what it leaves (criteria 1 and 11).
 * Only the safe code is ever logged: no path, no document id, no kind.
 */
class SecureTextArtifactDeleteEndStateTest {

    private val root = Files.createTempDirectory("beamdocs-text-delete").toFile()
    private val logger = mock<PrivacyLogger>()

    @After
    fun deleteRoot() {
        root.deleteRecursively()
    }

    @Test
    fun `an encrypted artifact that goes is gone without a log`() {
        val store = store()
        val ref = saved(store)

        assertTrue(store.deleteTextArtifact(ref))
        assertFalse(File(ref).exists())
        assertEquals(emptyList<String>(), loggedErrors())
    }

    @Test
    fun `a blank value, a value naming no file and a missing file are gone without a log`() {
        val store = store()
        val ref = saved(store)
        assertTrue(File(ref).delete())

        assertTrue(store.deleteTextArtifact(null))
        assertTrue(store.deleteTextArtifact(" "))
        assertTrue(store.deleteTextArtifact(File(root, "never-written.bdtxt").absolutePath))
        assertTrue(store.deleteTextArtifact(ref))
        assertEquals(emptyList<String>(), loggedErrors())
    }

    /** Ruling O1: not this store's to remove, and not a failure either. */
    @Test
    fun `an existing file that is not an encrypted text artifact is kept and answers true without a log`() {
        val store = store()
        val foreign = File(root, "files/SecureTextArtifacts/foreign.bdtxt").also {
            it.parentFile?.mkdirs()
            it.writeText("plain legacy value")
        }

        assertTrue(store.deleteTextArtifact(foreign.absolutePath))
        assertTrue(store.deleteTextArtifact("plain inline ocr text"))
        assertTrue(foreign.exists())
        assertEquals(emptyList<String>(), loggedErrors())
    }

    @Test
    fun `a file another cleaner removed while delete answered false is gone without a log`() {
        val store = store(deleteFile = { target -> target.delete(); false })
        val ref = saved(store)

        assertTrue(store.deleteTextArtifact(ref))
        assertEquals(emptyList<String>(), loggedErrors())
    }

    @Test
    fun `a delete that throws after the file went is gone without a log`() {
        val store = store(deleteFile = { target -> target.delete(); throw IOException("late") })
        val ref = saved(store)

        assertTrue(store.deleteTextArtifact(ref))
        assertEquals(emptyList<String>(), loggedErrors())
    }

    @Test
    fun `an encrypted artifact that stays is not gone and logs only the safe code`() {
        val store = store(deleteFile = { false })
        val ref = saved(store)

        assertFalse(store.deleteTextArtifact(ref))
        assertTrue(File(ref).exists())
        assertEquals(listOf(DELETE_FAILED), loggedErrors())
        assertNothingIdentifyingLogged(ref)
    }

    @Test
    fun `a delete that throws and leaves the file is not gone`() {
        val store = store(deleteFile = { throw IOException("refused") })
        val ref = saved(store)

        assertFalse(store.deleteTextArtifact(ref))
        assertTrue(File(ref).exists())
        assertEquals(listOf(DELETE_FAILED), loggedErrors())
    }

    @Test
    fun `an end state that cannot be read is not gone and logs the safe code`() {
        var deleted = false
        val store = store(
            deleteFile = { target -> deleted = true; target.delete() },
            fileExists = { target -> if (deleted) throw SecurityException("denied") else target.exists() }
        )
        val ref = saved(store)

        assertFalse(store.deleteTextArtifact(ref))
        assertEquals(listOf(DELETE_FAILED), loggedErrors())
    }

    /**
     * Criterion 11: the encryption fails after part of the file is on disk and the cleanup cannot
     * remove it. No ref comes back, the file stays for the orphan sweep (its name carries the
     * document id), and the log holds codes only.
     */
    @Test
    fun `a partial encrypted file a failed write cannot remove is reported by code only`() {
        val cipher = spy(DocumentEnvelopeCipher(StaticKeyProvider))
        doAnswer { invocation ->
            invocation.getArgument<File>(1).writeBytes("BDENC2-partial".toByteArray())
            throw IOException("encryption failed")
        }.whenever(cipher).encrypt(any(), any())
        val store = store(cipher = cipher, deleteFile = { false })

        val ref = store.saveTextArtifact(DOCUMENT_ID, SecureTextArtifactKind.OCR_LAYOUT, "recognized text")

        assertNull(ref)
        val left = File(root, "files/SecureTextArtifacts").listFiles().orEmpty().map { it.name }
        assertEquals(listOf("document_${DOCUMENT_ID}_ocr_layout.bdtxt"), left)
        assertEquals(listOf(WRITE_FAILED, DELETE_FAILED), loggedErrors())
        assertNothingIdentifyingLogged(File(root, "files/SecureTextArtifacts/${left.single()}").absolutePath)
        assertEquals("no plaintext temp is left", emptyList<String>(), File(root, "cache").list().orEmpty().toList())
    }

    @Test
    fun `a partial encrypted file the failed write removes leaves nothing and no delete code`() {
        val cipher = spy(DocumentEnvelopeCipher(StaticKeyProvider))
        doAnswer { invocation ->
            invocation.getArgument<File>(1).writeBytes("BDENC2-partial".toByteArray())
            throw IOException("encryption failed")
        }.whenever(cipher).encrypt(any(), any())
        val store = store(cipher = cipher)

        assertNull(store.saveTextArtifact(DOCUMENT_ID, SecureTextArtifactKind.OCR_LAYOUT, "recognized text"))
        assertEquals(emptyList<String>(), File(root, "files/SecureTextArtifacts").list().orEmpty().toList())
        assertEquals(listOf(WRITE_FAILED), loggedErrors())
    }

    private fun saved(store: EncryptedSecureDocumentStore): String =
        requireNotNull(store.saveTextArtifact(DOCUMENT_ID, SecureTextArtifactKind.OCR_LAYOUT, "recognized text"))

    private fun store(
        cipher: DocumentEnvelopeCipher = DocumentEnvelopeCipher(StaticKeyProvider),
        deleteFile: (File) -> Boolean = File::delete,
        fileExists: (File) -> Boolean = File::exists
    ): EncryptedSecureDocumentStore {
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        return EncryptedSecureDocumentStore(
            context,
            mock(),
            cipher,
            SystemDefaultZoneClock,
            TimeSource.Monotonic,
            logger,
            deleteFile,
            fileExists
        )
    }

    /** Raw codes of every `error` call: `SafeErrorCode` is a value class. */
    private fun loggedErrors(): List<String> =
        mockingDetails(logger).invocations
            .filter { it.method.name.startsWith("error") }
            .map { it.arguments[0].toString() }

    private fun assertNothingIdentifyingLogged(path: String) {
        val rendered = mockingDetails(logger).invocations.flatMap { it.arguments.toList() }.joinToString { "$it" }
        listOf(path, File(path).name, "ocr_layout", "document_", DOCUMENT_ID.toString()).forEach { secret ->
            assertFalse("log carries an identifying value", rendered.contains(secret))
        }
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> (index + 3).toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val DOCUMENT_ID = 4711L
        const val DELETE_FAILED = "secure_text_artifact_delete_failed"
        const val WRITE_FAILED = "secure_text_artifact_write_failed"
    }
}
