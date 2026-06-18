package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class EncryptedSecureDocumentStoreTest {
    @Test
    fun `secure pdf encrypts new document and removes plaintext source`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )

        val securePath = requireNotNull(store.securePdf(source.absolutePath))
        val readableBytes = store.withReadablePdf(securePath, ReadablePdfPurpose.VALIDATION) { readable ->
            assertTrue(readable.exists())
            assertEquals("pdf", readable.extension)
            assertNotEquals(source.name, readable.name)
            readable.readBytes()
        }

        assertFalse(source.exists())
        assertTrue(store.isSecurePath(securePath))
        assertTrue(store.exists(securePath))
        assertEquals(listOf<Byte>(7, 8, 9, 10), readableBytes?.toList())
        assertNotEquals(readableBytes?.toList(), java.io.File(securePath).readBytes().toList())
        assertEquals(emptyList<String>(), root.resolve("cache/SecureDocumentRead").list()?.toList().orEmpty())
    }

    @Test
    fun `shareable pdf copies are unique and ttl cleanup removes old copies`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))

        val first = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.SHARE))
        val second = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.SHARE))

        assertNotEquals(first.name, second.name)
        assertEquals(listOf<Byte>(7, 8, 9, 10), first.readBytes().toList())
        assertEquals(listOf<Byte>(7, 8, 9, 10), second.readBytes().toList())

        first.setLastModified(System.currentTimeMillis() - 11 * 60 * 1000L)
        requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.SHARE))

        assertFalse(first.exists())
        assertTrue(second.exists())
    }

    @Test
    fun `generated thumbnail is encrypted and materialized only through readable cache`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val pdfFileManager = mock<PdfFileManager>()
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val plainThumbnailBytes = byteArrayOf(1, 3, 5, 7)
        var generatedPlainThumbnail: File? = null
        whenever(pdfFileManager.generateThumbnail(any())).thenAnswer {
            root.resolve("plain-thumb.jpg").also { file ->
                file.writeBytes(plainThumbnailBytes)
                generatedPlainThumbnail = file
            }.absolutePath
        }
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))

        val thumbnailPath = requireNotNull(store.generateThumbnail(securePath))
        val readablePath = store.readableThumbnailPath(thumbnailPath)

        assertTrue(store.isSecurePath(thumbnailPath))
        assertFalse(generatedPlainThumbnail?.exists() == true)
        assertNotEquals(plainThumbnailBytes.toList(), File(thumbnailPath).readBytes().toList())
        assertArrayEquals(plainThumbnailBytes, File(readablePath).readBytes())
    }

    @Test
    fun `readable thumbnail path reuses existing cache for same secure ref`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val pdfFileManager = mock<PdfFileManager>()
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val plainThumbnailBytes = byteArrayOf(1, 3, 5, 7)
        whenever(pdfFileManager.generateThumbnail(any())).thenAnswer {
            root.resolve("plain-thumb.jpg").also { file ->
                file.writeBytes(plainThumbnailBytes)
            }.absolutePath
        }
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))
        val thumbnailPath = requireNotNull(store.generateThumbnail(securePath))

        val firstReadablePath = store.readableThumbnailPath(thumbnailPath)
        val secondReadablePath = store.readableThumbnailPath(thumbnailPath)

        assertEquals(firstReadablePath, secondReadablePath)
        assertArrayEquals(plainThumbnailBytes, File(secondReadablePath).readBytes())
        assertEquals(
            listOf(File(firstReadablePath).name),
            root.resolve("cache/SecureThumbnailRead").list()?.toList().orEmpty()
        )
    }

    @Test
    fun `text artifacts are encrypted readable and deletable by ref`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )

        val ref = requireNotNull(
            store.saveTextArtifact(
                documentId = 42L,
                kind = SecureTextArtifactKind.OCR_LAYOUT,
                text = """{"layoutVersion":1,"text":"recognized"}"""
            )
        )

        assertTrue(store.isSecurePath(ref))
        assertFalse(File(ref).readText(Charsets.ISO_8859_1).contains("recognized"))
        assertEquals("""{"layoutVersion":1,"text":"recognized"}""", store.readTextArtifact(ref))

        store.deleteTextArtifact(ref)

        assertFalse(File(ref).exists())
    }

    @Test
    fun `migration journal persists committed state and clears finished entries`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )
        val migration = PreparedDocumentStorageMigration(
            documentId = 7L,
            plainPdfPath = """C:\legacy\one.pdf""",
            securePdfPath = """C:\secure\one.bdpdf""",
            plainThumbnailPath = """C:\legacy\one-thumb.jpg""",
            secureThumbnailPath = """C:\secure\one.bdthumb""",
            committed = false
        )

        store.savePreparedMigration(migration)
        store.markMigrationCommitted(7L)

        assertEquals(listOf(migration.copy(committed = true)), store.loadPreparedMigrations())

        store.clearPreparedMigration(7L)

        assertEquals(emptyList<PreparedDocumentStorageMigration>(), store.loadPreparedMigrations())
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> (index + 1).toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }
}
