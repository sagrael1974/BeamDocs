package com.rafaelpaula.beamdocs.ocr.data

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.languageid.LanguageIdentifier
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import java.util.concurrent.Executors

/** B2: language identification runs on the injected default dispatcher, not a hard-coded one. */
class AndroidMlKitLanguageDetectorDispatcherTest {

    private val defaultExecutor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, DEFAULT_THREAD) }
    // Unconfined, not a dispatcher nobody drains: a wrong choice then runs on the test thread and fails the
    // thread assertion instead of hanging runBlocking.
    private val dispatchers = Dispatchers.Unconfined.let { other ->
        CoroutineDispatchers(main = other, io = other, default = defaultExecutor.asCoroutineDispatcher())
    }
    private val threads = mutableListOf<String>()

    @After
    fun tearDown() {
        defaultExecutor.shutdownNow()
    }

    @Test
    fun `identification is asked on the injected default`() = runBlocking {
        val identifier = mock<LanguageIdentifier> {
            on { identifyPossibleLanguages(any()) } doAnswer {
                record()
                throw IllegalStateException("no model on the JVM")
            }
        }
        mockStatic(LanguageIdentification::class.java).use { identification ->
            identification.`when`<LanguageIdentifier> {
                LanguageIdentification.getClient(any<LanguageIdentificationOptions>())
            }.thenReturn(identifier)
            val detector = AndroidMlKitLanguageDetector(mock<PrivacyLogger>(), dispatchers)

            val line = "A synthetic sentence long enough to sample."
            val detected = detector.detect(
                OcrDocumentText(
                    rawText = line,
                    extractionReady = line,
                    matchingReady = line,
                    lines = listOf(OcrTextLine(raw = line, normalized = line, lineIndex = 0))
                )
            )

            assertNull(detected)
            assertEquals(listOf(DEFAULT_THREAD), threads)
        }
    }

    private fun record() {
        // Coroutine debug mode appends " @coroutine#n" to the thread name.
        synchronized(threads) { threads += Thread.currentThread().name.substringBefore(" @") }
    }

    private companion object {
        const val DEFAULT_THREAD = "b2-injected-default"
    }
}
