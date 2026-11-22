package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import kotlin.time.TimeSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.io.IOException
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * SEC2c: [EncryptedSecureDocumentStore.deleteArtifact] answers whether the file is gone afterwards.
 * The answer and the log follow the end state, never what `File.delete()` returned.
 */
class EncryptedSecureDocumentStoreDeleteTest {

    private val root = Files.createTempDirectory("beamdocs-delete").toFile()
    private val logger = mock<PrivacyLogger>()
    private val pdfFileManager = mock<PdfFileManager>()

    @After
    fun deleteRoot() {
        root.deleteRecursively()
    }

    @Test
    fun `a source missing on entry is gone without a log`() {
        val store = store()

        assertTrue(store.deleteArtifact(File(root, "never-written.bdpdf").absolutePath))
        assertEquals(emptyList<String>(), loggedErrors())
    }

    @Test
    fun `a file another cleaner removed while delete answered false is gone without a log`() {
        val file = File(root, "raced.bdpdf").also { it.writeBytes(byteArrayOf(1)) }
        val store = store(deleteFile = { target -> target.delete(); false })

        assertTrue(store.deleteArtifact(file.absolutePath))
        assertFalse(file.exists())
        assertEquals(emptyList<String>(), loggedErrors())
    }

    @Test
    fun `a delete that throws after the file went is gone without a log`() {
        val file = File(root, "thrown-late.bdpdf").also { it.writeBytes(byteArrayOf(1)) }
        val store = store(deleteFile = { target -> target.delete(); throw IOException("late") })

        assertTrue(store.deleteArtifact(file.absolutePath))
        assertEquals(emptyList<String>(), loggedErrors())
    }

    @Test
    fun `a file that stays is not gone and logs only the safe code`() {
        val file = File(root, "kept.bdpdf").also { it.writeBytes(byteArrayOf(1)) }
        val store = store(deleteFile = { false })

        assertFalse(store.deleteArtifact(file.absolutePath))
        assertTrue(file.exists())
        assertEquals(listOf(DELETE_FAILED), loggedErrors())
    }

    @Test
    fun `a delete that throws and leaves the file is not gone`() {
        val file = File(root, "thrown.bdpdf").also { it.writeBytes(byteArrayOf(1)) }
        val store = store(deleteFile = { throw IOException("refused") })

        assertFalse(store.deleteArtifact(file.absolutePath))
        assertTrue(file.exists())
        assertEquals(listOf(DELETE_FAILED), loggedErrors())
    }

    /** The one real-filesystem refusal that behaves the same on Windows and Linux. */
    @Test
    fun `a non-empty directory on the real filesystem is not gone`() {
        val directory = File(root, "occupied").also { it.mkdirs() }
        File(directory, "inside").writeBytes(byteArrayOf(1))

        assertFalse(store(deleteFile = File::delete, fileExists = File::exists).deleteArtifact(directory.absolutePath))
        assertTrue(directory.exists())
        assertEquals(listOf(DELETE_FAILED), loggedErrors())
    }

    @Test
    fun `an end-state check that throws is not gone and logs the safe code`() {
        val file = File(root, "unknown.bdpdf").also { it.writeBytes(byteArrayOf(1)) }
        var deleted = false
        val store = store(
            deleteFile = { target -> deleted = true; target.delete() },
            fileExists = { target -> if (deleted) throw SecurityException("denied") else target.exists() }
        )

        assertFalse(store.deleteArtifact(file.absolutePath))
        assertEquals(listOf(DELETE_FAILED), loggedErrors())
    }

    @Test
    fun `an encrypted pdf whose deletion fails still forgets its readable pdf cache`() {
        val store = store(deleteFile = { false })
        val securePath = securePdf(store, "kept-pdf")
        val readable = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))
        assertTrue("precondition: a readable copy exists", readable.exists())

        assertFalse(store.deleteArtifact(securePath))

        assertTrue(File(securePath).exists())
        assertFalse("the readable pdf cache is forgotten", readable.exists())
    }

    @Test
    fun `an encrypted thumbnail whose deletion throws still forgets its readable thumbnail cache`() {
        val store = store(deleteFile = { throw IOException("refused") })
        val thumbnailPath = secureThumbnail(store)
        val readable = File(store.readableThumbnailPath(thumbnailPath))
        assertTrue("precondition: a readable copy exists", readable.exists())

        assertFalse(store.deleteArtifact(thumbnailPath))

        assertTrue(File(thumbnailPath).exists())
        assertFalse("the readable thumbnail cache is forgotten", readable.exists())
    }

    @Test
    fun `a source missing on entry forgets no readable cache`() {
        val store = store()
        val securePath = securePdf(store, "gone-first")
        val readable = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))
        assertTrue(File(securePath).delete())

        assertTrue(store.deleteArtifact(securePath))

        assertTrue("a missing source is not encrypted, so its cache is left alone", readable.exists())
        assertEquals(emptyList<String>(), loggedErrors())
    }

    private fun securePdf(store: EncryptedSecureDocumentStore, name: String): String {
        val plain = File(root, "$name.pdf").also { it.writeBytes(byteArrayOf(1, 2, 3, 4)) }
        return requireNotNull(store.securePdf(plain.absolutePath))
    }

    private fun secureThumbnail(store: EncryptedSecureDocumentStore): String {
        whenever(pdfFileManager.generateThumbnail(any())).thenAnswer {
            File(root, "plain-thumb.jpg").also { it.writeBytes(byteArrayOf(1, 3, 5, 7)) }.absolutePath
        }
        return requireNotNull(store.generateThumbnail(securePdf(store, "thumb-source")))
    }

    private fun store(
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
            pdfFileManager,
            DocumentEnvelopeCipher(StaticKeyProvider),
            SystemDefaultZoneClock,
            TimeSource.Monotonic,
            logger,
            deleteFile,
            fileExists
        )
    }

    /** Raw codes of every `error` call: [com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode] is a value class. */
    private fun loggedErrors(): List<String> =
        mockingDetails(logger).invocations
            .filter { it.method.name.startsWith("error") }
            .map { it.arguments[0].toString() }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> (index + 1).toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }

    private companion object {
        const val DELETE_FAILED = "secure_document_delete_failed"
    }
}
