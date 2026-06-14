package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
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

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> (index + 1).toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }
}
