package com.rafaelpaula.beamdocs.signatures.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * A signature file is replaced, never rewritten in place: whatever fails before the final move
 * leaves the previous signature intact, and two writes never run at the same time.
 */
class SignatureFileWriterTest {

    private lateinit var dir: File
    private lateinit var target: File

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("signature-writer").toFile()
        target = File(dir, "default_signature.enc").apply { writeBytes(OLD) }
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun `a completed write replaces the target and leaves no staging file`() = runBlocking {
        SignatureFileWriter().locked { replace(target) { staging -> staging.writeBytes(NEW) } }

        assertArrayEquals(NEW, target.readBytes())
        assertFalse(stagingFileFor(target).exists())
    }

    @Test
    fun `a write that fails part way keeps the previous signature`() = runBlocking {
        val failure = runCatching {
            SignatureFileWriter().locked {
                replace(target) { staging ->
                    staging.writeBytes(NEW.copyOf(2))
                    throw IOException("disk full")
                }
            }
        }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertArrayEquals(OLD, target.readBytes())
        assertFalse(stagingFileFor(target).exists())
    }

    @Test
    fun `a refused move keeps the previous signature`() = runBlocking {
        val writer = SignatureFileWriter(move = { _, _ -> throw IOException("move refused") })

        val failure = runCatching {
            writer.locked { replace(target) { staging -> staging.writeBytes(NEW) } }
        }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertArrayEquals(OLD, target.readBytes())
        assertFalse(stagingFileFor(target).exists())
    }

    @Test
    fun `a write that produces no file does not replace the target`() = runBlocking {
        val failure = runCatching {
            SignatureFileWriter().locked { replace(target) { } }
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertArrayEquals(OLD, target.readBytes())
    }

    @Test
    fun `a staging file left behind by a dead writer is discarded before writing`() = runBlocking {
        stagingFileFor(target).writeBytes(STALE)

        SignatureFileWriter().locked {
            replace(target) { staging ->
                assertFalse("the stale staging file must be gone first", staging.exists())
                staging.writeBytes(NEW)
            }
        }

        assertArrayEquals(NEW, target.readBytes())
    }

    @Test
    fun `concurrent writes run one at a time and leave one complete signature`() = runBlocking {
        val writer = SignatureFileWriter()
        val active = AtomicInteger()
        val maxActive = AtomicInteger()
        val payloads = (1..6).map { n -> ByteArray(PAYLOAD_BYTES) { n.toByte() } }

        withContext(Dispatchers.Default) {
            payloads.map { payload ->
                async {
                    writer.locked {
                        replace(target) { staging ->
                            maxActive.accumulateAndGet(active.incrementAndGet()) { a, b -> maxOf(a, b) }
                            try {
                                staging.outputStream().use { out ->
                                    for (offset in payload.indices step CHUNK_BYTES) {
                                        out.write(payload, offset, minOf(CHUNK_BYTES, payload.size - offset))
                                        Thread.sleep(1)
                                    }
                                }
                            } finally {
                                active.decrementAndGet()
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        assertEquals(1, maxActive.get())
        val stored = target.readBytes()
        assertTrue("the target must be exactly one of the payloads", payloads.any { it.contentEquals(stored) })
        assertFalse(stagingFileFor(target).exists())
    }

    @Test
    fun `a caller cancelled while waiting for the lock writes nothing and does not block the next one`() =
        runBlocking {
            val writer = SignatureFileWriter()
            val holding = CountDownLatch(1)
            val release = CountDownLatch(1)
            val holder = launch(Dispatchers.Default) {
                writer.locked {
                    holding.countDown()
                    release.await(5, TimeUnit.SECONDS)
                }
            }
            assertTrue(holding.await(5, TimeUnit.SECONDS))

            val wrote = AtomicBoolean(false)
            val waiter = launch(Dispatchers.Default) {
                writer.locked {
                    replace(target) { staging ->
                        wrote.set(true)
                        staging.writeBytes(NEW)
                    }
                }
            }
            delay(50)
            waiter.cancelAndJoin()
            release.countDown()
            holder.join()

            assertTrue(waiter.isCancelled)
            assertFalse(wrote.get())
            assertArrayEquals(OLD, target.readBytes())
            withTimeout(5_000) {
                writer.locked { replace(target) { staging -> staging.writeBytes(NEW) } }
            }
            assertArrayEquals(NEW, target.readBytes())
        }

    private companion object {
        val OLD = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        val NEW = byteArrayOf(8, 7, 6, 5, 4, 3, 2, 1, 0)
        val STALE = byteArrayOf(9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9, 9)
        const val PAYLOAD_BYTES = 48_000
        const val CHUNK_BYTES = 4_000
    }
}
