package com.rafaelpaula.beamdocs.core.di

import android.content.Context
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidSensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.file.FirstPagePreviewTempOwner
import com.rafaelpaula.beamdocs.core.file.PROCESS_LEFTOVER_MARGIN_MILLIS
import com.rafaelpaula.beamdocs.core.file.PdfFirstPagePreviewCache
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverOwner
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweep
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweepResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfDecryptTempOwner
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactTempOwner
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.signatures.data.SignaturesBindingModule
import com.rafaelpaula.beamdocs.signatures.data.SignatureWriteTempOwner
import dagger.Binds
import dagger.multibindings.IntoSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File
import java.nio.file.Files

/**
 * SEC2e: an empty owner set compiles and sweeps nothing, so the production contributions are
 * pinned here. `:app` has no Robolectric to build the Hilt graph, so this reads the modules'
 * `@Binds @IntoSet` declarations: every `:core:storage` temp family and the signature temp from
 * `:data:signatures` must be in the set, and the sweep must be the cache cleaner that runs them.
 * The signature family is swept here on a real directory, next to every other owner, because only
 * `:app` sees both the owner and the cleaner.
 */
class ProcessLeftoverOwnerBindingTest {

    private val root = Files.createTempDirectory("beamdocs-leftover-owners").toFile()
    private val cacheDir = File(root, "cache").also { it.mkdirs() }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `the owner set holds every core storage family and the signature temp`() {
        val owners = (intoSetOwners(SecureStorageModule::class.java) + intoSetOwners(SignaturesBindingModule::class.java))

        assertEquals(
            setOf(
                ReadablePdfDecryptTempOwner::class.java,
                FirstPagePreviewTempOwner::class.java,
                SecureTextArtifactTempOwner::class.java,
                SignatureWriteTempOwner::class.java
            ),
            owners.toSet()
        )
        assertEquals("one binding per owner", 4, owners.size)
    }

    @Test
    fun `the process leftover sweep is the cache cleaner that coordinates the owners`() {
        val sweepBindings = SecureStorageModule::class.java.declaredMethods
            .filter { it.isAnnotationPresent(Binds::class.java) && it.returnType == ProcessLeftoverSweep::class.java }
            .map { it.parameterTypes.single() }

        assertEquals(listOf(AndroidSensitiveOperationCacheCleaner::class.java), sweepBindings)
    }

    @Test
    fun `signature write temps older than the boundary minus margin go, all others stay`() {
        val old = file("sig-write-1.png", OLD)
        val kept = listOf(
            file("sig-write-2.png", BOUNDARY - PROCESS_LEFTOVER_MARGIN_MILLIS),
            file("sig-write-3.png", BOUNDARY - 5 * 60 * 1000L),
            file("sig-write-4.png", BOUNDARY + 60 * 60 * 1000L),
            file("sig-write-5.png", 0L)
        )
        val foreign = listOf(
            file("photo.png", OLD),
            file("sig-write-abc.png", OLD),
            file("regular.tmp", OLD),
            file("beamdocs_pdf_renderer_warmup.pdf", OLD),
            file("signatures-transient/sig-write-6.png", OLD),
            file("ShareDisplayNames/${"a".repeat(32)}.bdname", OLD)
        )

        val context = mock<Context> { on { cacheDir }.thenReturn(cacheDir) }
        whenever(context.applicationContext).thenReturn(context)
        val dispatchers = CoroutineDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined)
        val cleaner = AndroidSensitiveOperationCacheCleaner(
            context,
            PdfFirstPagePreviewCache(context, dispatchers, PrivacyLogger(), SystemDefaultZoneClock),
            setOf(
                ReadablePdfDecryptTempOwner(),
                FirstPagePreviewTempOwner(),
                SecureTextArtifactTempOwner(),
                SignatureWriteTempOwner()
            ),
            dispatchers
        )
        val result = runBlocking { cleaner.sweep(BOUNDARY) }

        assertFalse(old.exists())
        (kept + foreign).forEach { assertTrue("${it.name} must stay", it.exists()) }
        assertEquals(ProcessLeftoverSweepResult(removed = 1, kept = 4, failed = 0), result)
    }

    private fun file(relativePath: String, lastModified: Long): File =
        File(cacheDir, relativePath).also { file ->
            file.parentFile?.mkdirs()
            file.writeText("plaintext")
            assertTrue(file.setLastModified(lastModified))
        }

    private fun intoSetOwners(module: Class<*>): List<Class<*>> =
        module.declaredMethods
            .filter { method ->
                method.isAnnotationPresent(Binds::class.java) &&
                    method.isAnnotationPresent(IntoSet::class.java) &&
                    method.returnType == ProcessLeftoverOwner::class.java
            }
            .map { it.parameterTypes.single() }

    private companion object {
        const val BOUNDARY = 1_800_000_000_000L
        const val OLD = BOUNDARY - PROCESS_LEFTOVER_MARGIN_MILLIS - 1L
    }
}
