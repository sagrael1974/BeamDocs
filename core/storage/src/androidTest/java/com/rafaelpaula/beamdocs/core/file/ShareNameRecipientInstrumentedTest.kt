package com.rafaelpaula.beamdocs.core.file

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import java.io.File
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.SecretKey
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The share-name contract as a recipient in another app sees it. The recipient is the `shell` user
 * (its own UID, no access to this package's non-exported provider) running `content query` and
 * `content read`, so every read below crosses a UID boundary and goes through URI grants exactly as
 * WhatsApp or a PDF viewer would.
 */
@RunWith(AndroidJUnit4::class)
class ShareNameRecipientInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
    private val store = EncryptedShareDisplayNameStore(context.cacheDir, cipher, SystemDefaultZoneClock)
    private val createdFiles = mutableListOf<File>()
    private val grantedUris = mutableListOf<Uri>()
    private val createdTokens = mutableListOf<String>()

    @After
    fun tearDown() {
        grantedUris.forEach { uri -> context.revokeUriPermission(SHELL_PACKAGE, uri, READ_GRANT) }
        mainProvider().nameStoreOverride = null
        createdTokens.forEach(store::discard)
        createdFiles.forEach(File::delete)
    }

    @Test
    fun recipientReadsNameAndPdfOnlyWithTheGrant() = runBlocking<Unit> {
        val file = pdfFile()
        val intent = requireNotNull(
            shareManager().buildShareIntent(document(1L, file, "qa-a"), awaitPrepared = true)
        )
        val uri = requireNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        remember(uri)

        val deniedQuery = shell("content query --uri $uri --projection _display_name")
        assertDenied(deniedQuery)
        val deniedRead = shell("content read --uri $uri")
        assertDenied(deniedRead)
        assertEquals(0, deniedRead.stdout.size)

        grantAsTheIntentDoes(intent, uri)

        assertEquals("qa-a.pdf", recipientDisplayName(uri))
        assertArrayEquals(file.readBytes(), shell("content read --uri $uri").stdout)
    }

    @Test
    fun everyBulkItemGetsItsOwnNameAndAReadOnlyGrant() = runBlocking<Unit> {
        val files = List(3) { pdfFile() }
        val titles = listOf("qa-a", "Rechnung Müller", "Umowa źródłowa")
        val intent = requireNotNull(
            shareManager().buildBulkShareIntentAsync(
                files.mapIndexed { index, file -> document(index + 1L, file, titles[index]) }
            )
        )
        val streams = requireNotNull(
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        )
        val clip = requireNotNull(intent.clipData)
        val clipUris = List(clip.itemCount) { index -> clip.getItemAt(index).uri }
        streams.forEach(::remember)

        assertEquals(Intent.ACTION_SEND_MULTIPLE, intent.action)
        assertEquals(READ_GRANT, intent.flags and ALL_GRANT_FLAGS)
        assertEquals(streams, clipUris)
        assertEquals(3, streams.toSet().size)

        streams.forEachIndexed { index, uri ->
            assertDenied(shell("content query --uri $uri --projection _display_name"))
            grantAsTheIntentDoes(intent, uri)

            assertEquals("${titles[index]}.pdf", recipientDisplayName(uri))
            assertArrayEquals(files[index].readBytes(), shell("content read --uri $uri").stdout)
            assertDenied(shell("content delete --uri $uri"))
            assertTrue(files[index].isFile)
        }
    }

    @Test
    fun recipientColdStartsTheProviderAfterItsProcessDied() {
        val file = pdfFile()
        val coldAuthority = "${context.packageName}.coldprovider"
        val factory = PreparedShareUriFactory(
            nameStore = store,
            baseUriFactory = { FileProvider.getUriForFile(context, coldAuthority, it) }
        )
        val uri = created(factory.create(file, "qa-a")).uri
        remember(uri)
        context.grantUriPermission(SHELL_PACKAGE, uri, READ_GRANT)

        assertEquals("qa-a.pdf", recipientDisplayName(uri))
        val firstPid = requireNotNull(coldProviderPid())

        // Not a force-stop: the process dies, the grant and the cache stay, as after a low-memory kill.
        Process.killProcess(firstPid)
        awaitCondition { coldProviderPid() != firstPid }
        assertEquals(null, coldProviderPid())

        assertEquals("qa-a.pdf", recipientDisplayName(uri))
        assertArrayEquals(file.readBytes(), shell("content read --uri $uri").stdout)
        val secondPid = coldProviderPid()
        assertNotNull(secondPid)
        assertNotEquals(firstPid, secondPid)
    }

    @Test
    fun nameHoldsUntilExpiryThenFallsBackWhileThePdfStaysReadable() {
        var nowMillis = System.currentTimeMillis()
        val clockedStore = EncryptedShareDisplayNameStore(
            cacheDir = context.cacheDir,
            cipher = cipher,
            now = { nowMillis },
            random = SecureRandom(),
            syncFile = {},
            maxEntries = EncryptedShareDisplayNameStore.MAX_ENTRIES
        )
        mainProvider().nameStoreOverride = clockedStore
        val file = pdfFile()
        val share = created(PreparedShareUriFactory(context, clockedStore).create(file, "qa-a"))
        remember(share.uri)
        context.grantUriPermission(SHELL_PACKAGE, share.uri, READ_GRANT)
        val publishedAt = nowMillis
        assertEquals(publishedAt + ShareDisplayNameStore.TTL_MILLIS, share.expiresAtMillis)

        nowMillis = share.expiresAtMillis - 1
        assertEquals("qa-a.pdf", recipientDisplayName(share.uri))

        nowMillis = share.expiresAtMillis
        assertEquals("Scan.pdf", recipientDisplayName(share.uri))
        assertArrayEquals(file.readBytes(), shell("content read --uri ${share.uri}").stdout)

        nowMillis = publishedAt - 1
        assertEquals("Scan.pdf", recipientDisplayName(share.uri))
    }

    @Test
    fun neitherTheUriNorTheMetadataFilesCarryTheTitle() {
        val directory = File(context.cacheDir, EncryptedShareDisplayNameStore.DIRECTORY)
        val factory = PreparedShareUriFactory(context, store)
        val titles = listOf("Faktura Żółć qa-a", "Straße Ärger 2026", "Umowa 📄 najmu")

        titles.forEach { title ->
            val file = pdfFile()
            val share = created(factory.create(file, title))
            val uriText = share.uri.toString()
            val names = listOf(title, PdfExportFileNamePolicy.fileName(title))
            // The raw URI and the file path are not titles, but the store must not persist them either.
            val secrets = names + listOf(ShareBaseUri.of(uriText), file.name)

            names.forEach { name ->
                assertFalse(uriText.contains(Uri.encode(name)))
                assertFalse(Uri.decode(uriText).contains(name))
            }
            val entries = requireNotNull(directory.listFiles()).filter(File::isFile)
            assertTrue(entries.isNotEmpty())
            entries.forEach { entry ->
                val bytes = entry.readBytes()
                secrets.forEach { secret ->
                    assertFalse(entry.name.contains(secret))
                    listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE).forEach { charset ->
                        assertFalse(bytes.contains(secret.toByteArray(charset)))
                    }
                }
            }
        }
    }

    @Test
    fun readingOneNameDecryptsOnlyThatEntry() {
        val factory = PreparedShareUriFactory(context, store)
        repeat(STORE_NOISE_ENTRIES) { index -> created(factory.create(pdfFile(), "noise $index")) }
        val file = pdfFile()
        val share = created(factory.create(file, "qa-a"))
        remember(share.uri)
        context.grantUriPermission(SHELL_PACKAGE, share.uri, READ_GRANT)
        val keys = CountingKeyProvider(AndroidKeystoreDocumentEncryptionKeyProvider())
        // A fresh instance, as in a cold-started provider: no state beyond the files on disk.
        mainProvider().nameStoreOverride =
            EncryptedShareDisplayNameStore(context.cacheDir, DocumentEnvelopeCipher(keys), SystemDefaultZoneClock)

        assertEquals("qa-a.pdf", recipientDisplayName(share.uri))
        assertEquals(1, keys.fetches.get())
    }

    private fun shareManager(): ShareManager = ShareManager(
        context = context,
        documentStore = SecureDocumentStoreFactory.create(context, monotonic = TimeSource.Monotonic, clock = SystemDefaultZoneClock),
        ioDispatcher = Dispatchers.IO,
        shareUriFactory = PreparedShareUriFactory(context, store),
        elapsedRealtime = TimeSource.Monotonic,
        clock = SystemDefaultZoneClock::millis
    )

    private fun document(id: Long, file: File, title: String) = ShareableDocument(
        id = id,
        fileName = file.name,
        displayName = title,
        pdfPath = file.absolutePath
    )

    private fun created(result: PreparedShareUriResult): PreparedShareUri {
        assertTrue(result is PreparedShareUriResult.Created)
        return (result as PreparedShareUriResult.Created).shareUri.also { createdTokens += it.token }
    }

    /** Tracks a URI for cleanup: its grant, and the name token it carries. */
    private fun remember(uri: Uri) {
        grantedUris += uri
        uri.getQueryParameter(BeamDocsFileProvider.TOKEN_PARAMETER)?.let(createdTokens::add)
    }

    /** What the system does for each ClipData item when the intent starts an activity. */
    private fun grantAsTheIntentDoes(intent: Intent, uri: Uri) {
        context.grantUriPermission(SHELL_PACKAGE, uri, intent.flags and ALL_GRANT_FLAGS)
    }

    private fun recipientDisplayName(uri: Uri): String {
        val result = shell("content query --uri $uri --projection _display_name")
        val output = result.stdout.decodeToString()
        return requireNotNull(Regex("_display_name=(.*)").find(output)) {
            "no name row; stderr: ${result.stderr}"
        }.groupValues[1].trim()
    }

    private fun assertDenied(result: ShellResult) {
        assertFalse(result.stdout.decodeToString().contains("Row:"))
        assertTrue(result.stderr, result.stderr.contains("SecurityException"))
    }

    private fun mainProvider(): BeamDocsFileProvider {
        val client = requireNotNull(
            context.contentResolver.acquireContentProviderClient(BeamDocsFileProvider.authority(context))
        )
        return (client.localContentProvider as BeamDocsFileProvider).also { client.close() }
    }

    private fun coldProviderPid(): Int? =
        context.getSystemService(ActivityManager::class.java).runningAppProcesses
            ?.firstOrNull { it.processName == "${context.packageName}:coldprovider" }
            ?.pid

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 5_000L
        while (!condition()) {
            check(SystemClock.uptimeMillis() < deadline) { "condition not met in time" }
            SystemClock.sleep(50L)
        }
    }

    private fun shell(command: String): ShellResult {
        val (stdout, stdin, stderr) = instrumentation.uiAutomation.executeShellCommandRwe(command)
        stdin.close()
        val out = ParcelFileDescriptor.AutoCloseInputStream(stdout).use { it.readBytes() }
        val err = ParcelFileDescriptor.AutoCloseInputStream(stderr).use { it.readBytes() }
        return ShellResult(out, err.decodeToString())
    }

    private fun pdfFile(): File {
        val directory = File(context.cacheDir, "SecureDocumentRead").also { it.mkdirs() }
        val file = File(directory, "share-recipient-test-${System.nanoTime()}.pdf")
        file.writeBytes("%PDF-1.4\n".toByteArray() + ByteArray(4096) { (it * 31 and 0xFF).toByte() })
        createdFiles += file
        return file
    }

    private fun ByteArray.contains(needle: ByteArray): Boolean =
        needle.isNotEmpty() && (0..size - needle.size).any { start ->
            needle.indices.all { offset -> this[start + offset] == needle[offset] }
        }

    private class ShellResult(val stdout: ByteArray, val stderr: String)

    private class CountingKeyProvider(
        private val delegate: DocumentEncryptionKeyProvider
    ) : DocumentEncryptionKeyProvider {
        val fetches = AtomicInteger()

        override fun getOrCreateKey(): SecretKey {
            fetches.incrementAndGet()
            return delegate.getOrCreateKey()
        }
    }

    private companion object {
        const val SHELL_PACKAGE = "com.android.shell"
        const val READ_GRANT = Intent.FLAG_GRANT_READ_URI_PERMISSION
        const val ALL_GRANT_FLAGS = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        const val STORE_NOISE_ENTRIES = 40
    }
}
