package com.rafaelpaula.beamdocs.backup.data.usecase

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files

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
    private val useCase = RunEncryptedRestoreUseCase(context, mock<CommitBdbakRestoreUseCase>())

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
}
