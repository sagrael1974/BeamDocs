package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.platform.signatures.SignatureSource
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers

private val testDispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)

/**
 * Replacing the saved default, from Settings ([SignatureRepository.saveAsDefault]) or from
 * signing ([SignatureRepository.promoteToDefault]), must never lose the previous default: not on
 * a failed replacement, not on cancellation, and not when both run at once. Uses the real
 * Keystore-backed envelope, so it runs on device.
 */
@RunWith(AndroidJUnit4::class)
class SignatureReplacementTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
    private val failMove = AtomicBoolean(false)

    private val signaturesDir get() = File(context.filesDir, "signatures")
    private val transientDir get() = File(context.cacheDir, "signatures-transient")
    private val defaultEnc get() = File(signaturesDir, "default_signature.enc")

    @Before
    fun setUp() {
        signaturesDir.deleteRecursively()
        transientDir.deleteRecursively()
        failMove.set(false)
    }

    private fun repo(files: SignatureFileWriter = failableWriter()) =
        SignatureRepository(context, DrawnSignatureRenderer(), cipher, PrivacyLogger(), files, testDispatchers)

    private fun failableWriter() = SignatureFileWriter(move = { staging, target ->
        if (failMove.get()) throw IOException("move refused")
        Files.move(staging.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    })

    private fun drawn(offset: Float) = SignatureSource.Drawn(
        DrawnSignature(
            strokes = listOf(
                SignatureStroke(
                    listOf(
                        StrokePoint(0.1f, 0.5f, 1f, 0L),
                        StrokePoint(0.5f, offset, 1f, 16L),
                        StrokePoint(0.9f, 0.5f, 1f, 32L)
                    )
                )
            ),
            aspectRatio = 2f,
            inkColor = SignatureInkColor.Black
        )
    )

    private suspend fun storedDefault(repository: SignatureRepository): ByteArray? =
        repository.getDefaultSignature()?.let { repository.loadSignatureBytes(it.ref) }

    private fun assertNoStagingLeft() {
        assertFalse("no staging file may remain", File(signaturesDir, "default_signature.enc.part").exists())
    }

    @Test
    fun save_as_default_replaces_the_previous_default() = runBlocking {
        val repository = repo()
        assertNotNull(repository.saveAsDefault(drawn(0.2f)))
        val first = storedDefault(repository)

        assertNotNull(repository.saveAsDefault(drawn(0.8f)))

        val second = storedDefault(repository)
        assertNotNull(second)
        assertFalse("the default must hold the new signature", first!!.contentEquals(second!!))
        assertNoStagingLeft()
    }

    @Test
    fun save_as_default_keeps_the_previous_default_when_the_replacement_fails() = runBlocking {
        val repository = repo()
        assertNotNull(repository.saveAsDefault(drawn(0.2f)))
        val before = storedDefault(repository)
        failMove.set(true)

        assertNull(repository.saveAsDefault(drawn(0.8f)))

        assertArrayEquals(before, storedDefault(repository))
        assertNoStagingLeft()
    }

    @Test
    fun promote_to_default_replaces_the_previous_default() = runBlocking {
        val repository = repo()
        assertNotNull(repository.saveAsDefault(drawn(0.2f)))
        val transient = repository.prepareTransient(drawn(0.8f))!!
        val transientBytes = repository.loadSignatureBytes(transient.ref)

        val promoted = repository.promoteToDefault(transient)

        assertNotNull(promoted)
        assertArrayEquals(transientBytes, storedDefault(repository))
        assertNoStagingLeft()
    }

    @Test
    fun promote_to_default_keeps_the_previous_default_when_the_replacement_fails() = runBlocking {
        val repository = repo()
        assertNotNull(repository.saveAsDefault(drawn(0.2f)))
        val before = storedDefault(repository)
        val transient = repository.prepareTransient(drawn(0.8f))!!
        failMove.set(true)

        assertNull(repository.promoteToDefault(transient))

        assertArrayEquals(before, storedDefault(repository))
        assertNoStagingLeft()
    }

    /** A copy that cannot complete used to delete the default before it failed. */
    @Test
    fun promote_from_a_source_that_is_not_a_file_keeps_the_previous_default() = runBlocking {
        val repository = repo()
        assertNotNull(repository.saveAsDefault(drawn(0.2f)))
        val before = storedDefault(repository)
        val notAFile = File(transientDir, "not-a-file").apply { mkdirs() }

        assertNull(repository.promoteToDefault(SignatureItem(ref = notAFile.absolutePath, createdAt = 0L)))

        assertTrue(defaultEnc.isFile)
        assertArrayEquals(before, storedDefault(repository))
    }

    @Test
    fun cancelled_save_and_promote_keep_the_previous_default_and_release_the_lock() = runBlocking {
        val files = failableWriter()
        val repository = repo(files)
        assertNotNull(repository.saveAsDefault(drawn(0.2f)))
        val before = storedDefault(repository)
        val transient = repository.prepareTransient(drawn(0.8f))!!

        val holding = CountDownLatch(1)
        val release = CountDownLatch(1)
        val holder = launch(Dispatchers.Default) {
            files.locked {
                holding.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
        }
        assertTrue(holding.await(5, TimeUnit.SECONDS))
        val save = async(Dispatchers.Default) { repository.saveAsDefault(drawn(0.5f)) }
        val promote = async(Dispatchers.Default) { repository.promoteToDefault(transient) }
        delay(100)
        save.cancel()
        promote.cancel()
        release.countDown()
        holder.join()

        assertTrue(runCatching { save.await() }.exceptionOrNull() is CancellationException)
        assertTrue(runCatching { promote.await() }.exceptionOrNull() is CancellationException)
        assertArrayEquals(before, storedDefault(repository))
        assertNoStagingLeft()
        withTimeout(10_000) { assertNotNull(repository.saveAsDefault(drawn(0.5f))) }
    }

    @Test
    fun concurrent_save_and_promote_leave_one_complete_readable_default() = runBlocking {
        val repository = repo()
        assertNotNull(repository.saveAsDefault(drawn(0.2f)))
        val transient = repository.prepareTransient(drawn(0.8f))!!

        (1..6).flatMap { round ->
            listOf(
                async(Dispatchers.Default) { repository.saveAsDefault(drawn(0.3f + round * 0.05f)) },
                async(Dispatchers.Default) { repository.promoteToDefault(transient) }
            )
        }.awaitAll().forEach { assertNotNull(it) }

        val stored = storedDefault(repository)
        assertNotNull("the default must decrypt", stored)
        assertNotNull(
            "the default must be one complete PNG",
            BitmapFactory.decodeByteArray(stored, 0, stored!!.size)
        )
        assertNoStagingLeft()
    }
}
