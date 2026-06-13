package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
        val readable = requireNotNull(store.materializePdf(securePath))

        assertFalse(source.exists())
        assertTrue(store.isSecurePath(securePath))
        assertTrue(store.exists(securePath))
        assertEquals(listOf<Byte>(7, 8, 9, 10), readable.readBytes().toList())
        assertNotEquals(readable.readBytes().toList(), java.io.File(securePath).readBytes().toList())
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> (index + 1).toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }
}
