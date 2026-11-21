package com.rafaelpaula.beamdocs.core.file

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import java.io.File
import java.security.SecureRandom
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [BeamDocsFileProvider] and [PreparedShareUriFactory] through a real [ContentResolver], with the
 * provider registered only in this test APK's manifest and the name store on the real Keystore key.
 */
@RunWith(AndroidJUnit4::class)
class BeamDocsFileProviderInstrumentedTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val resolver: ContentResolver = context.contentResolver
    private val cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
    private val store = EncryptedShareDisplayNameStore(context.cacheDir, cipher, SystemDefaultZoneClock)
    private val factory = PreparedShareUriFactory(context, store)
    private val createdFiles = mutableListOf<File>()
    private val createdShares = mutableListOf<PreparedShareUri>()
    private lateinit var provider: BeamDocsFileProvider

    @Before
    fun setUp() {
        val client = requireNotNull(
            resolver.acquireContentProviderClient(BeamDocsFileProvider.authority(context))
        )
        provider = client.localContentProvider as BeamDocsFileProvider
        client.close()
        provider.nameStoreOverride = null
    }

    @After
    fun tearDown() {
        provider.nameStoreOverride = null
        createdShares.forEach(factory::discard)
        createdFiles.forEach(File::delete)
    }

    @Test
    fun query_returnsPreparedNameWhileUriCarriesOnlyToken() {
        val share = prepare(pdfFile(), "qa-a")

        val uri = share.uri.toString()
        assertFalse(uri.contains("qa-a"))
        assertEquals(listOf(share.token), share.uri.getQueryParameters(BeamDocsFileProvider.TOKEN_PARAMETER))
        assertTrue(share.token.matches(Regex("[0-9a-f]{32}")))
        assertEquals("qa-a.pdf", displayName(share.uri))
    }

    @Test
    fun query_appliesTheRecipientNamePolicy() {
        val share = prepare(pdfFile(), "  Rechnung Müller.pdf.BDPDF ")

        assertEquals("Rechnung Müller.pdf", displayName(share.uri))
    }

    @Test
    fun create_mintsANewTokenForEveryPreparation() {
        val file = pdfFile()
        val first = prepare(file, "qa-a")
        val second = prepare(file, "qa-b")

        assertNotEquals(first.token, second.token)
        assertEquals("qa-a.pdf", displayName(first.uri))
        assertEquals("qa-b.pdf", displayName(second.uri))
    }

    @Test
    fun query_keepsDelegateColumnsOrderAndTypes() {
        val file = pdfFile()
        val share = prepare(file, "qa-a")
        val projection = arrayOf(
            OpenableColumns.SIZE,
            OpenableColumns.DISPLAY_NAME,
            "unknown_column",
            OpenableColumns.DISPLAY_NAME
        )
        val delegateColumns = query(baseUri(share.uri), projection) { it.columnNames.toList() }

        query(share.uri, projection) { cursor ->
            assertEquals(delegateColumns, cursor.columnNames.toList())
            assertEquals(
                listOf(OpenableColumns.SIZE, OpenableColumns.DISPLAY_NAME, OpenableColumns.DISPLAY_NAME),
                cursor.columnNames.toList()
            )
            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals(Cursor.FIELD_TYPE_INTEGER, cursor.getType(0))
            assertEquals(file.length(), cursor.getLong(0))
            assertEquals(Cursor.FIELD_TYPE_STRING, cursor.getType(1))
            assertEquals("qa-a.pdf", cursor.getString(1))
            assertEquals("qa-a.pdf", cursor.getString(2))
        }
    }

    @Test
    fun query_withNullProjectionReturnsDefaultColumns() {
        val file = pdfFile()
        val share = prepare(file, "qa-a")

        query(share.uri, null) { cursor ->
            assertEquals(listOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), cursor.columnNames.toList())
            assertTrue(cursor.moveToFirst())
            assertEquals("qa-a.pdf", cursor.getString(0))
            assertEquals(file.length(), cursor.getLong(1))
        }
    }

    @Test
    fun query_withoutNameColumnReadsNoMetadata() {
        val file = pdfFile()
        val share = prepare(file, "qa-a")
        val counting = CountingStore(store)
        provider.nameStoreOverride = counting

        query(share.uri, arrayOf(OpenableColumns.SIZE)) { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(file.length(), cursor.getLong(0))
        }
        assertEquals(0, counting.reads)

        assertEquals("qa-a.pdf", displayName(share.uri))
        assertEquals(1, counting.reads)
    }

    @Test
    fun query_ignoresAndroidXDisplayNameAndForeignParameters() {
        val share = prepare(pdfFile(), "qa-a")
        val withForeign = Uri.parse("${share.uri}&displayName=evil.pdf&other=1#fragment")

        assertEquals("qa-a.pdf", displayName(withForeign))
    }

    @Test
    fun query_fallsBackToScanPdfWithoutExactlyOneValidToken() {
        val share = prepare(pdfFile(), "qa-a")
        val base = baseUri(share.uri)
        val parameter = BeamDocsFileProvider.TOKEN_PARAMETER

        assertEquals("Scan.pdf", displayName(base))
        assertEquals("Scan.pdf", displayName(Uri.parse("$base?displayName=qa-a.pdf")))
        assertEquals("Scan.pdf", displayName(Uri.parse("${share.uri}&$parameter=${share.token}")))
        assertEquals("Scan.pdf", displayName(Uri.parse("$base?$parameter=${share.token.uppercase()}")))
        assertEquals("Scan.pdf", displayName(Uri.parse("$base?$parameter=../${share.token}")))
        assertEquals("Scan.pdf", displayName(Uri.parse("$base?$parameter=${"0".repeat(32)}")))
    }

    @Test
    fun query_refusesATokenPresentedWithAnotherFile() {
        val shareA = prepare(pdfFile(), "qa-a")
        val shareB = prepare(pdfFile(), "qa-b")
        val swapped = Uri.parse("${baseUri(shareB.uri)}?${BeamDocsFileProvider.TOKEN_PARAMETER}=${shareA.token}")

        assertEquals(ShareDisplayNameReadResult.UriMismatch, store.read(shareA.token, swapped.toString()))
        assertEquals("Scan.pdf", displayName(swapped))
        assertEquals("qa-b.pdf", displayName(shareB.uri))
    }

    @Test
    fun query_fallsBackOnceTheNameIsDiscardedOrExpired() {
        val discarded = prepare(pdfFile(), "qa-a")
        factory.discard(discarded)
        assertEquals("Scan.pdf", displayName(discarded.uri))

        val pastStore = EncryptedShareDisplayNameStore(
            cacheDir = context.cacheDir,
            cipher = cipher,
            now = { System.currentTimeMillis() - ShareDisplayNameStore.TTL_MILLIS - 1_000L },
            random = SecureRandom(),
            syncFile = {},
            maxEntries = EncryptedShareDisplayNameStore.MAX_ENTRIES
        )
        val expired = requireNotNull(
            PreparedShareUriFactory(context, pastStore).create(pdfFile(), "qa-a") as?
                PreparedShareUriResult.Created
        ).shareUri.also(createdShares::add)

        assertEquals(ShareDisplayNameReadResult.Expired, store.read(expired.token, expired.uri.toString()))
        assertEquals("Scan.pdf", displayName(expired.uri))
    }

    @Test
    fun openAndType_areUnchangedByTheToken() {
        val file = pdfFile()
        val share = prepare(file, "qa-a")

        assertEquals("application/pdf", resolver.getType(share.uri))
        val bytes = requireNotNull(resolver.openInputStream(share.uri)).use { it.readBytes() }
        assertArrayEquals(file.readBytes(), bytes)
    }

    private fun prepare(file: File, title: String): PreparedShareUri {
        val result = factory.create(file, title)
        assertTrue(result is PreparedShareUriResult.Created)
        return (result as PreparedShareUriResult.Created).shareUri.also(createdShares::add)
    }

    private fun pdfFile(): File {
        val directory = File(context.cacheDir, "SecureDocumentRead").also { it.mkdirs() }
        val file = File(directory, "share-name-test-${System.nanoTime()}.pdf")
        file.writeBytes("%PDF-1.4\n".toByteArray() + ByteArray(2048) { (it and 0x7F).toByte() })
        createdFiles += file
        return file
    }

    private fun baseUri(uri: Uri): Uri = Uri.parse(ShareBaseUri.of(uri.toString()))

    private fun displayName(uri: Uri): String =
        query(uri, arrayOf(OpenableColumns.DISPLAY_NAME)) { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getString(0)
        }

    private fun <T> query(uri: Uri, projection: Array<String>?, block: (Cursor) -> T): T =
        requireNotNull(resolver.query(uri, projection, null, null, null)).use(block)

    private class CountingStore(private val delegate: ShareDisplayNameStore) : ShareDisplayNameStore by delegate {
        @Volatile
        var reads = 0

        override fun read(token: String, sharedUri: String): ShareDisplayNameReadResult {
            reads += 1
            return delegate.read(token, sharedUri)
        }
    }
}
