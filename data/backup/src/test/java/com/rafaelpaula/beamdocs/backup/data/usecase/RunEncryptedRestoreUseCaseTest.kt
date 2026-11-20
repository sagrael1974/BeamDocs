package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.BDBAK_DOCUMENT_PDF_KIND
import com.rafaelpaula.beamdocs.backup.data.BDBAK_FORMAT_VERSION
import com.rafaelpaula.beamdocs.backup.data.BdbakEntryPlan
import com.rafaelpaula.beamdocs.backup.data.BdbakFormatLimits
import com.rafaelpaula.beamdocs.backup.data.BdbakKdfParams
import com.rafaelpaula.beamdocs.backup.data.BdbakSavedSignatureAccess
import com.rafaelpaula.beamdocs.backup.data.FakeSavedSignatureRepository
import com.rafaelpaula.beamdocs.backup.data.NoSignatureExpectedDecoder
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamWriteResult
import com.rafaelpaula.beamdocs.backup.data.BdbakStreamingArchiveWriter
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

/** The production dispatchers the backup classes hard-coded before B2, so these tests keep their threading. */
private val backupDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * Guard for the decrypted staging of an encrypted restore. The outer `withContext` already hands a
 * cancelled caller its cancellation, so this test pins the cleanup, not the catch's `ensureActive`.
 */
class RunEncryptedRestoreUseCaseTest {

    private val cacheDir = Files.createTempDirectory("bdbak-restore-cancel").toFile()
    private val resolver = mock<ContentResolver>()
    private val context = mock<Context> {
        on { cacheDir } doReturn this@RunEncryptedRestoreUseCaseTest.cacheDir
        on { contentResolver } doReturn resolver
    }
    private val commit = mock<CommitBdbakRestoreUseCase>()
    private val useCase = RunEncryptedRestoreUseCase(
        context,
        commit,
        BdbakSavedSignatureAccess(FakeSavedSignatureRepository(), NoSignatureExpectedDecoder),
        dispatchers = backupDispatchers
    )

    @After
    fun tearDown() {
        cacheDir.deleteRecursively()
    }

    @Test
    fun `a cancelled restore still wipes the staging and the password`() = runTest {
        val staging = File(cacheDir, "BdbakRestoreStaging").apply {
            mkdirs()
            File(this, "plain.pdf").writeText("decrypted")
        }
        val password = WipeablePassword.from("password123".toCharArray())
        lateinit var caller: Job
        var result: EncryptedRestoreResult? = null
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenAnswer {
            caller.cancel()
            throw IllegalStateException("provider gone")
        }

        caller = launch { result = useCase(OperationalUri.from(mock<Uri>()), password) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
        assertFalse("the decrypted staging must not outlive the restore", staging.exists())
        assertTrue(password.isWiped())
    }

    /** `withContext` refuses a cancelled caller before its block, so the block's `finally` never runs. */
    @Test
    fun `a restore cancelled before it starts still wipes the password`() = runTest {
        val password = WipeablePassword.from("password123".toCharArray())

        val caller = launch {
            currentCoroutineContext().job.cancel()
            useCase(OperationalUri.from(mock<Uri>()), password)
        }
        caller.join()

        assertTrue(caller.isCancelled)
        assertTrue(password.isWiped())
    }

    /**
     * BK2a: an archive newer than this reader's format is refused as an invalid archive before
     * anything is staged or committed. The archive is a real one with only its header version raised:
     * the header is plaintext and validated before the key is derived.
     */
    @Test
    fun `an archive of a newer format is refused before the commit is ever called`() = runTest {
        val newer = archiveBytes().withFormatVersion(BDBAK_FORMAT_VERSION + 1)
        whenever(resolver.query(any(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(null)
        whenever(resolver.openInputStream(any())).thenReturn(ByteArrayInputStream(newer))

        val result = useCase(OperationalUri.from(mock<Uri>()), WipeablePassword.from(PASSWORD.toCharArray()))

        assertEquals(EncryptedRestoreResult(restored = 0, failed = 0, error = EncryptedRestoreError.INVALID_ARCHIVE), result)
        verifyNoInteractions(commit)
        assertFalse("nothing is left staged", File(cacheDir, "BdbakRestoreStaging").exists())
    }

    private suspend fun archiveBytes(): ByteArray {
        val pdf = byteArrayOf(1, 2, 3)
        val output = ByteArrayOutputStream()
        val written = BdbakStreamingArchiveWriter().write(
            output = output,
            password = WipeablePassword.from(PASSWORD.toCharArray()),
            appVersion = "1.0.0",
            createdAt = 1L,
            plan = listOf(BdbakEntryPlan("dpdf:00000000-0000-4000-8000-000000000001", BDBAK_DOCUMENT_PDF_KIND, pdf.size.toLong(), 1L)),
            kdfParams = BdbakKdfParams(version = 1, iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS, saltBytes = 16),
            readPlaintext = { pdf.copyOf() }
        )
        assertTrue(written is BdbakStreamWriteResult.Success)
        return output.toByteArray()
    }

    /** The header is length-prefixed plaintext JSON; a one-digit version swap keeps its length. */
    private fun ByteArray.withFormatVersion(version: Int): ByteArray {
        val text = String(this, Charsets.ISO_8859_1)
        val current = Regex("(\"formatVersion\"\\s*:\\s*)$BDBAK_FORMAT_VERSION\\b")
        check(current.findAll(text).count() == 1) { "the header must name the format once" }
        return current.replace(text) { "${it.groupValues[1]}$version" }.toByteArray(Charsets.ISO_8859_1)
    }

    private companion object {
        const val PASSWORD = "restore-password"
    }
}
