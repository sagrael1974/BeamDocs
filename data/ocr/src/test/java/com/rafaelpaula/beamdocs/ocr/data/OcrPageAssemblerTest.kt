package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutBuilder
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ocr.OcrDocumentSource
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.core.ocr.OcrPagePlanner
import com.rafaelpaula.beamdocs.core.ocr.OcrPageRoute
import com.rafaelpaula.beamdocs.core.ocr.OcrPlannedPage
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityScorer
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriagePolicy
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.ocr.formatting.CanonicalOcrTextLayoutMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Page selection and assembly without `PdfRenderer` (design plan §3, Slice 16c). Bitmap
 * recognition is a fake that records which pages it was asked for. All text is synthetic.
 */
class OcrPageAssemblerTest {

    @Test
    fun `mixed pages are assembled in page order with their own sources`() = runTest {
        val recognizer = FakeRecognizer(texts = mapOf(1 to "Seite 2 gescannt Rechnung", 3 to "Seite 4 gescannt Anlage"))

        val result = assemble(
            routes = listOf(
                OcrPageRoute.NATIVE_TEXT,
                OcrPageRoute.BITMAP_OCR,
                OcrPageRoute.NATIVE_TEXT,
                OcrPageRoute.BITMAP_OCR
            ),
            nativeTexts = listOf("Seite 1 nativ Rechnung", "", "Seite 3 nativ Betrag", "Anlage 2"),
            recognizer = recognizer
        )

        assertEquals(
            "Seite 1 nativ Rechnung\n\nSeite 2 gescannt Rechnung\n\nSeite 3 nativ Betrag\n\nSeite 4 gescannt Anlage",
            result.text
        )
        assertEquals(
            listOf(
                OcrPageOutcome.NATIVE_TEXT,
                OcrPageOutcome.OCR_TEXT,
                OcrPageOutcome.NATIVE_TEXT,
                OcrPageOutcome.OCR_TEXT
            ),
            result.coverage.pages.map { it.outcome }
        )
        assertEquals(OcrDocumentSource.MIXED, result.source)
        assertEquals(listOf(1, 3), recognizer.recognizedPages)
        assertEquals(listOf(0, 1, 2, 3), result.blocks.map { it.pageIndex })

        val layout = CanonicalOcrLayoutBuilder.fromExtraction(result)
        assertEquals(listOf("NATIVE_PDF_TEXT", "OCR", "NATIVE_PDF_TEXT", "OCR"), layout.pages.map { it.source })
        assertEquals(result.text, layout.extractedTextSnapshot)
    }

    @Test
    fun `a failed page is recorded and the pages around it are kept`() = runTest {
        val failedPages = mutableListOf<Int>()

        val result = assemble(
            routes = listOf(OcrPageRoute.NATIVE_TEXT, OcrPageRoute.BITMAP_OCR, OcrPageRoute.NATIVE_TEXT),
            nativeTexts = listOf("Seite 1 nativ Rechnung", "Anlage 2", "Seite 3 nativ Betrag"),
            recognizer = FakeRecognizer(failures = setOf(1)),
            onPageFailed = failedPages::add
        )

        assertEquals("Seite 1 nativ Rechnung\n\nSeite 3 nativ Betrag", result.text)
        // The page's rejected native text is not promoted to output because its OCR failed.
        assertFalse(result.text.contains("Anlage 2"))
        assertEquals(
            listOf(OcrPageOutcome.NATIVE_TEXT, OcrPageOutcome.OCR_FAILED, OcrPageOutcome.NATIVE_TEXT),
            result.coverage.pages.map { it.outcome }
        )
        assertEquals(listOf(1), result.coverage.failedPageIndices)
        assertEquals(listOf(1), failedPages)
        assertFalse(result.coverage.isComplete)
        // The failed page keeps its place in the layout but adds nothing to the stored text snapshot.
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(result)
        assertEquals(listOf(0, 1, 2), layout.pages.map { it.pageIndex })
        assertEquals(result.text, layout.extractedTextSnapshot)
    }

    @Test
    fun `a page recognized without text is no text, not a failure`() = runTest {
        val result = assemble(
            routes = listOf(OcrPageRoute.BITMAP_OCR, OcrPageRoute.BITMAP_OCR),
            nativeTexts = emptyList(),
            recognizer = FakeRecognizer(texts = mapOf(0 to "Seite 1 gescannt Rechnung"))
        )

        assertEquals(
            listOf(OcrPageOutcome.OCR_TEXT, OcrPageOutcome.OCR_NO_TEXT),
            result.coverage.pages.map { it.outcome }
        )
        assertTrue(result.coverage.isComplete)
        assertEquals(OcrDocumentSource.OCR, result.source)
    }

    @Test
    fun `an 80-page scan recognizes its first 40 pages and reports the other 40 as skipped`() = runTest {
        val recognizer = FakeRecognizer(texts = (0 until 80).associateWith { "Seite ${it + 1} gescannt" })
        val plan = OcrPagePlanner.plan(
            report = OcrSourceTriagePolicy.nativeUnavailable(pageCount = 80),
            pageCount = 80,
            bitmapOcrBudget = PdfProcessingPolicy.MAX_OCR_PAGES
        )

        val result = OcrPageAssembler.assemble(
            plan = plan,
            nativePages = emptyList(),
            recognize = recognizer::recognize,
            onPageFailed = {}
        )

        assertEquals((0 until 40).toList(), recognizer.recognizedPages)
        assertEquals(80, result.coverage.totalPages)
        assertEquals(40, result.coverage.bitmapOcrAttemptedPageCount)
        assertEquals((40 until 80).toList(), result.coverage.skippedPageIndices)
        assertTrue(result.text.contains("Seite 40 gescannt"))
        assertFalse(result.text.contains("Seite 41 gescannt"))
    }

    @Test
    fun `an 80-page document with a rejected page at index 59 recognizes only that page`() = runTest {
        val pageTexts = List(80) { if (it == 59) "" else nativePage(it) }
        val recognizer = FakeRecognizer(texts = mapOf(59 to "Seite 60 gescannt"))
        val plan = OcrPagePlanner.plan(
            report = OcrSourceTriagePolicy.evaluateNativeText(pageTexts),
            pageCount = pageTexts.size,
            bitmapOcrBudget = PdfProcessingPolicy.MAX_OCR_PAGES
        )

        val result = OcrPageAssembler.assemble(
            plan = plan,
            nativePages = pageTexts.mapIndexed { index, text -> OcrNativePageText(text, blocksFor(index, text)) },
            recognize = recognizer::recognize,
            onPageFailed = {}
        )

        assertEquals(listOf(59), recognizer.recognizedPages)
        assertEquals(79, result.coverage.nativeTextPageCount)
        assertTrue(result.coverage.isComplete)
        val beforeIndex = result.text.indexOf(nativePage(58))
        val scannedIndex = result.text.indexOf("Seite 60 gescannt")
        val afterIndex = result.text.indexOf(nativePage(60))
        assertTrue(beforeIndex in 0 until scannedIndex)
        assertTrue(scannedIndex < afterIndex)
    }

    @Test
    fun `cancellation while recognizing a page propagates without a result or a page failure`() = runTest {
        val failedPages = mutableListOf<Int>()
        val recognizer = FakeRecognizer(cancelAt = 1)
        var result: OcrExtractionResult? = null

        val thrown = runCatching {
            result = assemble(
                routes = List(3) { OcrPageRoute.BITMAP_OCR },
                nativeTexts = emptyList(),
                recognizer = recognizer,
                onPageFailed = failedPages::add
            )
        }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertNull(result)
        assertEquals(listOf(0, 1), recognizer.recognizedPages)
        assertTrue(failedPages.isEmpty())
    }

    @Test
    fun `a cancelled job recognizes no further page`() = runTest {
        val recognizer = FakeRecognizer(cancelJobAt = 0)
        var result: OcrExtractionResult? = null

        val job = launch {
            result = assemble(
                routes = List(3) { OcrPageRoute.BITMAP_OCR },
                nativeTexts = emptyList(),
                recognizer = recognizer
            )
        }
        job.join()

        assertTrue(job.isCancelled)
        assertNull(result)
        assertEquals(listOf(0), recognizer.recognizedPages)
    }

    @Test
    fun `text after a skipped page keeps its offsets and entities through the stored layout`() = runTest {
        val scannedText = "Zahlbar bis 30.06.2026 IBAN DE89 3704 0044 0532 0130 00"
        val result = assemble(
            routes = listOf(OcrPageRoute.NATIVE_TEXT, OcrPageRoute.SKIPPED_BY_BUDGET, OcrPageRoute.BITMAP_OCR),
            nativeTexts = listOf("Rechnung 12 vom 14.05.2026 Kundennummer 4711", "", ""),
            recognizer = FakeRecognizer(texts = mapOf(2 to scannedText))
        )
        val stored = CanonicalOcrLayoutCodec.decode(
            CanonicalOcrLayoutCodec.encode(CanonicalOcrLayoutBuilder.fromExtraction(result))
        )

        val viewerLayout = CanonicalOcrTextLayoutMapper.toLayout(stored)

        assertEquals(listOf(1), stored.coverage?.skippedPageIndices)
        // Viewer, copy and share use this text; search keeps its whitespace projection of the same text.
        assertEquals(result.text, viewerLayout.plainText)
        viewerLayout.blocks.forEach { block ->
            assertEquals(
                block.lines.joinToString("\n") { it.text },
                viewerLayout.plainText.substring(block.startOffset, block.endOffset)
            )
        }
        val scannedStart = viewerLayout.plainText.indexOf(scannedText)
        val entities = OcrTextEntityReader.default().read(viewerLayout.plainText).entities
        assertTrue(entities.all { it.startOffset >= 0 && it.endOffset <= viewerLayout.plainText.length })
        assertTrue(entities.any { it.startOffset >= scannedStart })
    }

    private suspend fun assemble(
        routes: List<OcrPageRoute>,
        nativeTexts: List<String>,
        recognizer: FakeRecognizer,
        onPageFailed: (Int) -> Unit = {}
    ): OcrExtractionResult =
        OcrPageAssembler.assemble(
            plan = routes.mapIndexed { index, route -> OcrPlannedPage(pageIndex = index, route = route) },
            nativePages = nativeTexts.mapIndexed { index, text -> OcrNativePageText(text, blocksFor(index, text)) },
            recognize = recognizer::recognize,
            onPageFailed = onPageFailed
        )

    private class FakeRecognizer(
        private val texts: Map<Int, String> = emptyMap(),
        private val failures: Set<Int> = emptySet(),
        private val cancelAt: Int? = null,
        private val cancelJobAt: Int? = null
    ) {
        val recognizedPages = mutableListOf<Int>()

        suspend fun recognize(pageIndex: Int): OcrRecognizedPage {
            recognizedPages += pageIndex
            if (pageIndex == cancelAt) throw CancellationException("worker stopped")
            if (pageIndex == cancelJobAt) currentCoroutineContext().job.cancel()
            if (pageIndex in failures) throw IllegalStateException("render failed")
            val text = texts[pageIndex].orEmpty()
            val blocks = blocksFor(pageIndex, text)
            return OcrRecognizedPage(
                text = text,
                blocks = blocks,
                quality = OcrQualityScorer.scorePage(
                    pageIndex = pageIndex,
                    source = OcrExtractionSource.OCR,
                    text = text,
                    blockCount = blocks.size,
                    lineCount = blocks.sumOf { it.lines.size },
                    usedPreprocessFallback = false
                )
            )
        }
    }

    private companion object {
        fun nativePage(index: Int): String =
            "Seite ${index + 1} Rechnung Kundennummer Zahlungsziel Betrag Bankverbindung"

        fun blocksFor(pageIndex: Int, text: String): List<OcrExtractedTextBlock> =
            if (text.isBlank()) {
                emptyList()
            } else {
                listOf(
                    OcrExtractedTextBlock(
                        pageIndex = pageIndex,
                        blockIndex = 0,
                        lines = listOf(
                            OcrExtractedTextLine(text, pageIndex = pageIndex, blockIndex = 0, lineIndex = 0)
                        )
                    )
                )
            }
    }
}
