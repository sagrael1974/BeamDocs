package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class EncryptedSecureDocumentStoreTest {

    @Test
    fun `constructor does not clean readable caches before explicit startup maintenance`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val expiredPdf = root.resolve("cache/SecureDocumentRead/expired.pdf").also { file ->
            file.parentFile?.mkdirs()
            file.writeBytes(byteArrayOf(1))
            file.setLastModified(System.currentTimeMillis() - 11 * 60 * 1000L)
        }
        val expiredThumbnail = root.resolve("cache/SecureThumbnailRead/expired.jpg").also { file ->
            file.parentFile?.mkdirs()
            file.writeBytes(byteArrayOf(1))
            file.setLastModified(System.currentTimeMillis() - 11 * 60 * 1000L)
        }

        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )

        assertTrue(expiredPdf.exists())
        assertTrue(expiredThumbnail.exists())

        store.cleanupExpiredCaches()

        assertFalse(expiredPdf.exists())
        assertFalse(expiredThumbnail.exists())
    }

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
        assertEquals(1, root.resolve("cache/SecureDocumentRead").list()?.size ?: 0)
    }

    @Test
    fun `reads a legacy v1 document from disk without migrating it`() {
        // Envelope plan §5.2.2 / E1 regression guard: after the writer flipped to v2, a document
        // already stored in the legacy v1 format must still materialize to its original bytes.
        val root = Files.createTempDirectory("beamdocs-encrypted-store-v1").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        val plainBytes = byteArrayOf(11, 22, 33, 44, 55)
        val plain = root.resolve("plain.pdf").also { it.writeBytes(plainBytes) }
        val legacy = root.resolve("files").resolve("legacy.bdpdf")
        cipher.encryptV1(plain, legacy)
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )

        assertEquals(DocumentEnvelopeFormat.V1, cipher.formatVersion(legacy))
        assertTrue(store.isSecurePath(legacy.absolutePath))
        val readableBytes = store.withReadablePdf(legacy.absolutePath, ReadablePdfPurpose.VALIDATION) { readable ->
            readable.readBytes()
        }
        assertArrayEquals(plainBytes, readableBytes)
    }

    @Test
    fun `plaintextSizeOf matches the decrypted length for legacy and current envelopes`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store-size").toFile()
        val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        val store = storeFor(root, cipher)
        val plainBytes = ByteArray(4096) { it.toByte() }
        val plain = root.resolve("plain.pdf").also { it.writeBytes(plainBytes) }
        val v1 = root.resolve("files/v1.bdpdf").also { cipher.encryptV1(plain, it) }
        val v2 = root.resolve("files/v2.bdpdf").also { cipher.encryptV2(plain, it) }

        val readableV1 = store.withReadablePdf(v1.absolutePath, ReadablePdfPurpose.BACKUP) { it.length() }
        val readableV2 = store.withReadablePdf(v2.absolutePath, ReadablePdfPurpose.BACKUP) { it.length() }

        assertNotNull(readableV1)
        assertNotNull(readableV2)
        assertEquals(plainBytes.size.toLong(), readableV1)
        assertEquals(plainBytes.size.toLong(), readableV2)
        assertEquals(readableV1, store.plaintextSizeOf(v1.absolutePath))
        assertEquals(readableV2, store.plaintextSizeOf(v2.absolutePath))
        assertEquals(null, store.plaintextSizeOf(root.resolve("missing.bdpdf").absolutePath))
    }

    @Test
    fun `createSecureMigrationCopy upgrades a legacy v1 document to v2 preserving content`() {
        val root = Files.createTempDirectory("beamdocs-migrate-v1").toFile()
        val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        val store = storeFor(root, cipher)
        val plainBytes = ByteArray(300) { it.toByte() }
        val plain = root.resolve("plain.pdf").also { it.writeBytes(plainBytes) }
        val legacy = root.resolve("files").resolve("legacy.bdpdf").also { cipher.encryptV1(plain, it) }

        val result = store.createSecureMigrationCopy(legacy.absolutePath)

        assertTrue(result is SecureDocumentMigrationCopyResult.Created)
        val v2Path = (result as SecureDocumentMigrationCopyResult.Created).securePdfPath
        assertEquals(DocumentEnvelopeFormat.V2, cipher.formatVersion(File(v2Path)))
        val readableBytes = store.withReadablePdf(v2Path, ReadablePdfPurpose.VALIDATION) { it.readBytes() }
        assertArrayEquals(plainBytes, readableBytes)
    }

    @Test
    fun `createSecureMigrationCopy leaves an already-v2 document in place`() {
        val root = Files.createTempDirectory("beamdocs-migrate-v2").toFile()
        val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        val store = storeFor(root, cipher)
        val plain = root.resolve("plain.pdf").also { it.writeBytes(ByteArray(64) { it.toByte() }) }
        val v2 = root.resolve("files").resolve("secure.bdpdf").also { cipher.encrypt(plain, it) }

        assertTrue(store.createSecureMigrationCopy(v2.absolutePath) is SecureDocumentMigrationCopyResult.AlreadySecure)
    }

    @Test
    fun `deleteMigratedPlaintext removes a v1 original but never a v2 file`() {
        val root = Files.createTempDirectory("beamdocs-delete-migrated").toFile()
        val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        val store = storeFor(root, cipher)
        val plain = root.resolve("plain.pdf").also { it.writeBytes(ByteArray(64) { it.toByte() }) }
        val v1 = root.resolve("files").resolve("legacy.bdpdf").also { cipher.encryptV1(plain, it) }
        val v2 = root.resolve("files").resolve("secure.bdpdf").also { cipher.encrypt(plain, it) }

        assertTrue(store.deleteMigratedPlaintext(v1.absolutePath))
        assertFalse(v1.exists())

        assertTrue(store.deleteMigratedPlaintext(v2.absolutePath))
        assertTrue(v2.exists())
    }

    @Test
    fun `secure pdf seeds reusable readable cache from plaintext source`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val cipher = spy(DocumentEnvelopeCipher(StaticKeyProvider))
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )

        val securePath = requireNotNull(store.securePdf(source.absolutePath))
        val seededCacheFiles = root.resolve("cache/SecureDocumentRead").listFiles().orEmpty()
        clearInvocations(cipher)
        val shareFile = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))

        assertFalse(source.exists())
        assertEquals(1, seededCacheFiles.size)
        assertEquals(seededCacheFiles.single().absolutePath, shareFile.absolutePath)
        assertTrue(shareFile.name.matches(Regex("""pdf-[0-9a-f]{24}\.pdf""")))
        assertFalse(shareFile.name.contains("scan", ignoreCase = true))
        assertEquals(listOf<Byte>(7, 8, 9, 10), shareFile.readBytes().toList())
        verify(cipher, never()).decrypt(any(), any())
    }

    @Test
    fun `readable pdf scope uses seeded cache without deleting it after OCR read`() {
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
        val seededCacheFile = root.resolve("cache/SecureDocumentRead").listFiles().orEmpty().single()

        val ocrReadablePath = store.withReadablePdf(securePath, ReadablePdfPurpose.OCR) { readable ->
            assertEquals(seededCacheFile.absolutePath, readable.absolutePath)
            assertEquals(listOf<Byte>(7, 8, 9, 10), readable.readBytes().toList())
            readable.absolutePath
        }

        assertEquals(seededCacheFile.absolutePath, ocrReadablePath)
        assertTrue(seededCacheFile.exists())
        assertEquals(
            listOf(seededCacheFile.name),
            root.resolve("cache/SecureDocumentRead").list()?.toList().orEmpty()
        )
    }

    @Test
    fun `shareable pdf copy reuses readable viewer cache`() {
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

        val viewerScope = requireNotNull(store.openReadablePdfScope(securePath, ReadablePdfPurpose.PREVIEW_RENDER))
        val viewerFile = viewerScope.file

        viewerScope.close()
        val shareFile = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.SHARE))

        assertTrue(viewerFile.exists())
        assertEquals(viewerFile.absolutePath, shareFile.absolutePath)
        assertTrue(shareFile.name.matches(Regex("""pdf-[0-9a-f]{24}\.pdf""")))
        assertFalse(shareFile.name.contains("scan", ignoreCase = true))
        assertEquals(listOf<Byte>(7, 8, 9, 10), shareFile.readBytes().toList())
        assertEquals(
            listOf(shareFile.name),
            root.resolve("cache/SecureDocumentRead").list()?.toList().orEmpty()
        )
    }

    @Test
    fun `deleting one secure artifact preserves other readable pdf cache entries`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val firstSource = root.resolve("first.pdf").also { it.writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val secondSource = root.resolve("second.pdf").also { it.writeBytes(byteArrayOf(5, 6, 7, 8)) }
        val cipher = spy(DocumentEnvelopeCipher(StaticKeyProvider))
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )
        val firstSecurePath = requireNotNull(store.securePdf(firstSource.absolutePath))
        val secondSecurePath = requireNotNull(store.securePdf(secondSource.absolutePath))
        val firstCacheFile = requireNotNull(store.createShareablePdfCopy(firstSecurePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))
        val secondCacheFile = requireNotNull(store.createShareablePdfCopy(secondSecurePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))
        assertEquals(
            setOf(firstCacheFile.name, secondCacheFile.name),
            root.resolve("cache/SecureDocumentRead").list()?.toSet().orEmpty()
        )
        clearInvocations(cipher)

        store.deleteArtifact(secondSecurePath)
        val reusedFirstCache = requireNotNull(store.createShareablePdfCopy(firstSecurePath, ReadablePdfPurpose.VIEWER_SESSION))

        assertEquals(firstCacheFile.absolutePath, reusedFirstCache.absolutePath)
        assertTrue(firstCacheFile.exists())
        assertFalse(secondCacheFile.exists())
        assertEquals(
            listOf(firstCacheFile.name),
            root.resolve("cache/SecureDocumentRead").list()?.toList().orEmpty()
        )
        verify(cipher, never()).decrypt(any(), any())
    }

    @Test
    fun `renaming secure pdf migrates readable cache to new storage path`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val cipher = spy(DocumentEnvelopeCipher(StaticKeyProvider))
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))
        val originalCacheFile = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))
        clearInvocations(cipher)

        val renamedPath = requireNotNull(store.renamePdf(securePath, "renamed.pdf"))
        val viewerCacheFile = requireNotNull(store.createShareablePdfCopy(renamedPath, ReadablePdfPurpose.VIEWER_SESSION))

        assertFalse(File(securePath).exists())
        assertTrue(File(renamedPath).exists())
        assertFalse(originalCacheFile.exists())
        assertEquals(listOf<Byte>(7, 8, 9, 10), viewerCacheFile.readBytes().toList())
        assertEquals(
            listOf(viewerCacheFile.name),
            root.resolve("cache/SecureDocumentRead").list()?.toList().orEmpty()
        )
        verify(cipher, never()).decrypt(any(), any())
    }

    @Test
    fun `legacy preview render purpose reuses viewer session cache`() {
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

        val legacyScope = requireNotNull(store.openReadablePdfScope(securePath, ReadablePdfPurpose.PREVIEW_RENDER))
        val legacyPath = legacyScope.file.absolutePath
        legacyScope.close()
        val viewerScope = requireNotNull(store.openReadablePdfScope(securePath, ReadablePdfPurpose.VIEWER_SESSION))
        val viewerPath = viewerScope.file.absolutePath
        viewerScope.close()
        val legacyMetadata = readablePdfMaterializeTimingMetadata(
            durationMs = 3L,
            purpose = ReadablePdfPurpose.PREVIEW_RENDER,
            status = "cache_hit",
            encrypted = true,
            fileSizeBytes = File(securePath).length()
        ).asLogString()

        assertEquals(legacyPath, viewerPath)
        assertTrue(legacyMetadata.contains("purpose=viewer_session"))
        assertFalse(legacyMetadata.contains("purpose=preview_render"))
    }

    @Test
    fun `post scan preview cache is reused by viewer session`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val cipher = spy(DocumentEnvelopeCipher(StaticKeyProvider))
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))

        val postScan = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))
        clearInvocations(cipher)
        val viewer = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.VIEWER_SESSION))

        assertEquals(postScan.absolutePath, viewer.absolutePath)
        verify(cipher, never()).decrypt(any(), any())
    }

    @Test
    fun `secure source mtime change does not invalidate seeded readable pdf cache`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val cipher = spy(DocumentEnvelopeCipher(StaticKeyProvider))
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))
        val seededCacheFile = root.resolve("cache/SecureDocumentRead").listFiles().orEmpty().single()
        File(securePath).setLastModified(System.currentTimeMillis() + 5_000L)
        clearInvocations(cipher)

        val readable = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))

        assertEquals(seededCacheFile.absolutePath, readable.absolutePath)
        assertEquals(listOf<Byte>(7, 8, 9, 10), readable.readBytes().toList())
        verify(cipher, never()).decrypt(any(), any())
    }

    @Test
    fun `secure pdf materialize timing metadata avoids raw source values`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val sensitiveToken = "PrivateTitleOcrContent"
        val source = root.resolve("$sensitiveToken.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val metadata = readablePdfMaterializeTimingMetadata(
            durationMs = 12L,
            purpose = ReadablePdfPurpose.POST_SCAN_PREVIEW,
            status = "seeded",
            encrypted = true,
            fileSizeBytes = source.length(),
            pageCount = 2
        ).asLogString()

        assertTrue(metadata.contains("durationMs=12"))
        assertTrue(metadata.contains("purpose=post_scan_preview"))
        assertTrue(metadata.contains("status=seeded"))
        assertTrue(metadata.contains("fileSizeBucket=lt_64kb"))
        assertTrue(metadata.contains("pageCount=2"))
        assertFalse(metadata.contains(root.absolutePath))
        assertFalse(metadata.contains(source.name))
        assertFalse(metadata.contains(sensitiveToken))
        assertFalse(metadata.contains("content://"))
    }

    @Test
    fun `expired readable pdf cache is materialized again`() {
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
        first.writeBytes(byteArrayOf(99, 99, 99))
        first.setLastModified(System.currentTimeMillis() - 11 * 60 * 1000L)
        val second = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.SHARE))

        assertEquals(first.absolutePath, second.absolutePath)
        assertEquals(listOf<Byte>(7, 8, 9, 10), second.readBytes().toList())
    }

    @Test
    fun `readable pdf cache refreshes when secure source fingerprint changes`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))

        val first = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.SHARE))
        val replacement = root.resolve("replacement.pdf").also { it.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6)) }
        cipher.encrypt(replacement, File(securePath))
        File(securePath).setLastModified(System.currentTimeMillis() + 2_000L)
        val second = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.SHARE))

        assertEquals(first.absolutePath, second.absolutePath)
        assertEquals(listOf<Byte>(1, 2, 3, 4, 5, 6), second.readBytes().toList())
    }

    @Test
    fun `concurrent readable pdf requests wait for one decrypt`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val decryptEntered = CountDownLatch(1)
        val releaseDecrypt = CountDownLatch(1)
        val cipher = spy(DocumentEnvelopeCipher(StaticKeyProvider))
        doAnswer { invocation ->
            decryptEntered.countDown()
            releaseDecrypt.await()
            invocation.callRealMethod()
        }.whenever(cipher).decrypt(any(), any())
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))
        root.resolve("cache/SecureDocumentRead").listFiles().orEmpty().forEach { file -> file.delete() }
        clearInvocations(cipher)
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val results = mutableListOf<File?>()
        val threads = List(2) {
            Thread {
                ready.countDown()
                start.await()
                val file = store.createShareablePdfCopy(securePath, ReadablePdfPurpose.SHARE)
                synchronized(results) { results += file }
            }
        }

        threads.forEach { it.start() }
        ready.await()
        start.countDown()
        assertTrue(decryptEntered.await(5, TimeUnit.SECONDS))
        releaseDecrypt.countDown()
        threads.forEach { it.join() }

        val readableFiles = synchronized(results) { results.filterNotNull() }
        assertEquals(2, readableFiles.size)
        assertEquals(1, readableFiles.map { it.absolutePath }.distinct().size)
        verify(cipher, times(1)).decrypt(any(), any())
        assertEquals(
            listOf(requireNotNull(readableFiles.first()).name),
            root.resolve("cache/SecureDocumentRead").list()?.toList().orEmpty()
        )
    }

    @Test
    fun `failed readable pdf materialization clears inflight and cache file`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        val cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = mock(),
            cipher = cipher
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))
        root.resolve("cache/SecureDocumentRead").listFiles().orEmpty().forEach { file -> file.delete() }
        File(securePath).writeBytes(
            byteArrayOf('B'.code.toByte(), 'D'.code.toByte(), 'P'.code.toByte(), 'D'.code.toByte(), 'F'.code.toByte(), '1'.code.toByte()) +
                ByteArray(12) { index -> index.toByte() } +
                byteArrayOf(1, 2, 3)
        )

        val failed = store.createShareablePdfCopy(securePath, ReadablePdfPurpose.POST_SCAN_PREVIEW)

        assertEquals(null, failed)
        assertTrue(root.resolve("cache/SecureDocumentRead").listFiles().orEmpty().none { file -> file.extension == "tmp" })

        val replacement = root.resolve("replacement.pdf").also { it.writeBytes(byteArrayOf(4, 5, 6, 7)) }
        cipher.encrypt(replacement, File(securePath))
        val recovered = requireNotNull(store.createShareablePdfCopy(securePath, ReadablePdfPurpose.POST_SCAN_PREVIEW))

        assertEquals(listOf<Byte>(4, 5, 6, 7), recovered.readBytes().toList())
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
    fun `concurrent readable thumbnail requests share one cache file`() {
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
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val results = mutableListOf<String>()
        val threads = List(2) {
            Thread {
                ready.countDown()
                start.await()
                val readablePath = store.readableThumbnailPath(thumbnailPath)
                synchronized(results) { results += readablePath }
            }
        }

        threads.forEach { it.start() }
        ready.await()
        start.countDown()
        threads.forEach { it.join() }

        val readablePaths = synchronized(results) { results.toList() }
        assertEquals(2, readablePaths.size)
        assertEquals(1, readablePaths.distinct().size)
        assertArrayEquals(plainThumbnailBytes, File(readablePaths.first()).readBytes())
        assertEquals(
            listOf(File(readablePaths.first()).name),
            root.resolve("cache/SecureThumbnailRead").list()?.toList().orEmpty()
        )
    }

    @Test
    fun `readable thumbnail cache cleanup is throttled across cache hits`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val pdfFileManager = mock<PdfFileManager>()
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        whenever(pdfFileManager.generateThumbnail(any())).thenAnswer {
            root.resolve("plain-thumb.jpg").also { file ->
                file.writeBytes(byteArrayOf(1, 3, 5, 7))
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
        val expiredJunk = root.resolve("cache/SecureThumbnailRead/expired-junk.jpg").also { file ->
            file.writeBytes(byteArrayOf(9))
            file.setLastModified(System.currentTimeMillis() - 11 * 60 * 1000L)
        }

        repeat(3) {
            assertEquals(firstReadablePath, store.readableThumbnailPath(thumbnailPath))
        }

        assertTrue(expiredJunk.exists())
    }

    @Test
    fun `readable thumbnail cache cleanup runs after throttle window`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val pdfFileManager = mock<PdfFileManager>()
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        whenever(pdfFileManager.generateThumbnail(any())).thenAnswer {
            root.resolve("plain-thumb.jpg").also { file ->
                file.writeBytes(byteArrayOf(1, 3, 5, 7))
            }.absolutePath
        }
        val store = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )
        val securePath = requireNotNull(store.securePdf(source.absolutePath))
        val thumbnailPath = requireNotNull(store.generateThumbnail(securePath))
        val expiredJunk = root.resolve("cache/SecureThumbnailRead/expired-junk.jpg").also { file ->
            file.parentFile?.mkdirs()
            file.writeBytes(byteArrayOf(9))
            file.setLastModified(System.currentTimeMillis() - 11 * 60 * 1000L)
        }
        forceReadableThumbnailCleanupWindowElapsed(store)

        store.readableThumbnailPath(thumbnailPath)

        assertFalse(expiredJunk.exists())
    }

    @Test
    fun `delete artifact clears readable thumbnail cache without in-memory mapping`() {
        val root = Files.createTempDirectory("beamdocs-encrypted-store").toFile()
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        val pdfFileManager = mock<PdfFileManager>()
        val source = root.resolve("scan.pdf").also { it.writeBytes(byteArrayOf(7, 8, 9, 10)) }
        whenever(pdfFileManager.generateThumbnail(any())).thenAnswer {
            root.resolve("plain-thumb.jpg").also { file ->
                file.writeBytes(byteArrayOf(1, 3, 5, 7))
            }.absolutePath
        }
        val firstStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )
        val securePath = requireNotNull(firstStore.securePdf(source.absolutePath))
        val thumbnailPath = requireNotNull(firstStore.generateThumbnail(securePath))
        val readablePath = firstStore.readableThumbnailPath(thumbnailPath)
        val secondStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(StaticKeyProvider)
        )

        secondStore.deleteArtifact(thumbnailPath)

        assertFalse(File(readablePath).exists())
        assertFalse(File(thumbnailPath).exists())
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

    private fun storeFor(root: File, cipher: DocumentEnvelopeCipher): EncryptedSecureDocumentStore {
        val context = mock<Context> {
            on { filesDir }.thenReturn(root.resolve("files").also { it.mkdirs() })
            on { cacheDir }.thenReturn(root.resolve("cache").also { it.mkdirs() })
        }
        whenever(context.applicationContext).thenReturn(context)
        return EncryptedSecureDocumentStore(context = context, pdfFileManager = mock(), cipher = cipher)
    }

    private object StaticKeyProvider : DocumentEncryptionKeyProvider {
        private val key = SecretKeySpec(ByteArray(32) { index -> (index + 1).toByte() }, "AES")

        override fun getOrCreateKey(): SecretKey = key
    }

    private fun forceReadableThumbnailCleanupWindowElapsed(store: EncryptedSecureDocumentStore) {
        val field = EncryptedSecureDocumentStore::class.java
            .getDeclaredField("lastReadableThumbnailCacheCleanupAtMillis")
        field.isAccessible = true
        field.setLong(store, System.currentTimeMillis() - 31_000L)
    }

}
