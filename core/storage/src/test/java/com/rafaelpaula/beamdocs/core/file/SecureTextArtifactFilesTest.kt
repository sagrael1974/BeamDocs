package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class SecureTextArtifactFilesTest {

    private val root = Files.createTempDirectory("beamdocs-text-artifacts").toFile()
    private val filesDir = File(root, "files").also { it.mkdirs() }
    private val cacheDir = File(root, "cache").also { it.mkdirs() }
    private val artifacts = SecureTextArtifactFiles(
        filesDir = filesDir,
        cacheDir = cacheDir,
        cipher = DocumentEnvelopeCipher(StaticKeyProvider),
        privacyLogger = PrivacyLogger()
    )

    @Test
    fun `round trips OCR text through an encrypted file`() {
        val text = """{"layoutVersion":1,"text":"recognized"}"""

        val ref = requireNotNull(artifacts.save(7L, SecureTextArtifactKind.OCR_LAYOUT, text))

        assertEquals(text, artifacts.read(ref))
        assertFalse("the stored file must not hold the text in the clear", File(ref).readText(Charsets.ISO_8859_1).contains("recognized"))
    }

    @Test
    fun `leaves no plaintext behind after a write or a read`() {
        // The decrypted OCR text is the most revealing thing the app holds. It may exist only for
        // the duration of the call, on the failure path as well as the success one.
        val ref = requireNotNull(artifacts.save(1L, SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, "sensitive body text"))
        artifacts.read(ref)

        assertEquals(emptyList<String>(), cacheDir.listFiles().orEmpty().map { it.name })
    }

    @Test
    fun `a failed read cleans up its temporary file too`() {
        val corrupt = File(filesDir, "corrupt.bdtxt").also { file ->
            val real = File(requireNotNull(artifacts.save(2L, SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, "text")))
            file.writeBytes(real.readBytes().copyOf(12))
        }

        assertNull(artifacts.read(corrupt.absolutePath))
        assertEquals(emptyList<String>(), cacheDir.listFiles().orEmpty().map { it.name })
    }

    @Test
    fun `blank text is not stored at all`() {
        assertNull(artifacts.save(3L, SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, "   "))
    }

    @Test
    fun `an inline value is returned unchanged`() {
        // Rows written before the artifacts existed hold the text itself, not a ref. A read cannot
        // tell them apart other than by looking at the file, so it must pass them through.
        assertEquals("plain inline ocr text", artifacts.read("plain inline ocr text"))
        assertNull(artifacts.read(null))
        assertNull(artifacts.read(""))
    }

    @Test
    fun `delete removes an encrypted artifact and ignores an inline value`() {
        val ref = requireNotNull(artifacts.save(4L, SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, "text"))

        artifacts.delete(ref)
        artifacts.delete("plain inline ocr text")

        assertFalse(File(ref).exists())
    }

    @Test
    fun `two artifacts of the same kind for one document do not collide`() {
        val first = requireNotNull(artifacts.save(5L, SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, "first"))
        val second = requireNotNull(artifacts.save(5L, SecureTextArtifactKind.OCR_TEXT_SNAPSHOT, "second"))

        assertTrue(first != second)
        assertEquals("first", artifacts.read(first))
        assertEquals("second", artifacts.read(second))
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> index.toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }
}
