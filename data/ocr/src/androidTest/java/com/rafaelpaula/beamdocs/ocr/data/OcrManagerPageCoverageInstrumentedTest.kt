package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.ocr.OcrDocumentSource
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionEvent
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionObserver
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionStage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

private val ocrDispatchers = CoroutineDispatchers(main = Dispatchers.Main, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * The real `PdfRenderer -> ML Kit` path with per-page source selection (design plan §3, Slices 16c
 * and 16d: page coverage and suspect-encoding triage), on synthetic PDFs built here. Each case records the page outcomes, which pages bitmap OCR
 * recognized, how many recognitions ran and how long extraction took. The log line carries counts
 * and flags only, never recognized text. Native text needs API 35; the page budget over many
 * scanned pages is covered on the JVM by `OcrPageAssemblerTest` instead of 40+ recognitions here.
 */
@RunWith(AndroidJUnit4::class)
class OcrManagerPageCoverageInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = OcrManager(PrivacyLogger(), ocrDispatchers)
    private val files = mutableListOf<File>()

    @After
    fun deleteFiles() {
        files.forEach(File::delete)
    }

    @Test
    fun nativeTextOnEveryPage() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val run = extract(generatedPdf(List(3) { Page.Native(pageText(it)) }))
        report("native-3", run, "hasLastPage" to run.result.text.contains(token(2)))

        assertEquals(OcrDocumentSource.NATIVE_PDF_TEXT, run.result.source)
        assertEquals(0, run.recognitions)
        assertTrue(run.result.coverage.isComplete)
        assertTrue(run.result.text.contains(token(2)))
    }

    @Test
    fun oneBlankPageBetweenNativePagesKeepsBothNeighbours() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val run = extract(generatedPdf(listOf(Page.Native(pageText(0)), Page.Blank, Page.Native(pageText(2)))))
        report("native-blank-native", run)

        assertEquals(OcrDocumentSource.MIXED, run.result.source)
        assertEquals(setOf(1), run.recognizedPages)
        assertEquals(
            listOf(OcrPageOutcome.NATIVE_TEXT, OcrPageOutcome.OCR_NO_TEXT, OcrPageOutcome.NATIVE_TEXT),
            run.outcomes
        )
        assertTrue(run.result.text.contains(token(0)))
        assertTrue(run.result.text.contains(token(2)))
    }

    @Test
    fun oneScannedPageNextToANativePageRecognizesOnlyTheScan() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val run = extract(generatedPdf(listOf(Page.Native(pageText(0)), Page.Scanned(pageText(1)))))
        report("native-scanned", run, "hasScannedToken" to run.result.text.contains(token(1)))

        assertEquals(OcrDocumentSource.MIXED, run.result.source)
        assertEquals(setOf(1), run.recognizedPages)
        assertEquals(listOf(OcrPageOutcome.NATIVE_TEXT, OcrPageOutcome.OCR_TEXT), run.outcomes)
        assertTrue(run.result.text.contains(token(0)))
    }

    @Test
    fun fortyOnePagesWithABlankFirstPageKeepsThePageAfterForty() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val pages = listOf(Page.Blank) + (1..40).map { Page.Native(pageText(it)) }
        val run = extract(generatedPdf(pages))
        report(
            "blank-then-40-native",
            run,
            "hasPage40Token" to run.result.text.contains(token(39)),
            "hasPage41Token" to run.result.text.contains(token(40))
        )

        assertEquals(setOf(0), run.recognizedPages)
        assertEquals(41, run.result.coverage.totalPages)
        assertEquals(40, run.result.coverage.nativeTextPageCount)
        assertTrue(run.result.coverage.isComplete)
        assertTrue(run.result.text.contains(token(40)))
    }

    @Test
    fun correctGlyphsWithAWrongUnicodeMapAreReplacedByBitmapOcr() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val run = extract(handcraftedPdf(damage = Damage.UNICODE_MAP_ONLY))
        report("wrong-tounicode", run, *markerFlags(run.result))

        // The page draws ä and ü, but its text layer maps them to ‰ and ¸ (the A02 shape). Triage
        // rejects the layer as suspect encoding; OCR reads the drawn glyphs instead.
        assertEquals(setOf(0), run.recognizedPages)
        assertEquals(listOf(OcrPageOutcome.OCR_TEXT), run.outcomes)
        assertFalse(run.result.text.contains('‰'))
        assertFalse(run.result.text.contains('¸'))
        assertTrue(run.result.text.contains('ä'))
        assertTrue(run.result.text.contains('ü'))
        assertTrue(run.result.text.contains("Kundennummer"))
    }

    @Test
    fun damagedGlyphsGoToBitmapOcrWithoutUsingTheSuspectText() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val run = extract(handcraftedPdf(damage = Damage.GLYPHS_AND_TEXT))
        report("macroman-glyphs", run, *markerFlags(run.result))

        // Here the glyphs themselves show ‰ and ¸, so OCR cannot restore the umlauts. It reads the
        // page without them, which passes as a replacement; the suspect native layer is never used.
        assertEquals(setOf(0), run.recognizedPages)
        assertEquals(listOf(OcrPageOutcome.OCR_TEXT), run.outcomes)
        assertFalse(run.result.text.contains("CONTROL::"))
        assertFalse(run.result.text.contains('‰'))
        assertFalse(run.result.text.contains('¸'))
        assertTrue(run.result.text.contains("Kundennummer"))
    }

    @Test
    fun anAcceptedHandcraftedPageKeepsItsTextAndMarkerNextToABlankPage() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val run = extract(handcraftedPdf(damage = Damage.NONE, blankPagesAfter = 1))
        report("handcrafted-clean-blank", run, *markerFlags(run.result))

        // No encoding evidence: the text layer, invisible literal marker included, stays native and
        // only the blank page is recognized.
        assertEquals(OcrDocumentSource.MIXED, run.result.source)
        assertEquals(setOf(1), run.recognizedPages)
        assertTrue(run.result.text.contains("CONTROL::"))
        assertTrue(run.result.text.contains("Kundennummer"))
    }

    @Test
    fun aSuspectPageAfterTheBudgetIsSkippedAndItsTextIsNotUsed() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val run = extract(handcraftedPdf(damage = Damage.UNICODE_MAP_ONLY, blankPagesBefore = BitmapOcrBudget))
        report("budget-then-suspect", run, *markerFlags(run.result))

        assertEquals((0 until BitmapOcrBudget).toSet(), run.recognizedPages)
        assertEquals(listOf(BitmapOcrBudget), run.result.coverage.skippedPageIndices)
        assertFalse(run.result.text.contains("Kundennummer"))
    }

    @Test
    fun cancellationStopsRecognitionWithoutAPageFailureOrAResult() {
        val file = generatedPdf(List(3) { Page.Scanned(pageText(it)) })
        val events = mutableListOf<OcrExtractionEvent>()
        var result: OcrExtractionResult? = null

        runBlocking {
            val job = launch(Dispatchers.Default) {
                val job = coroutineContext.job
                val observer = object : OcrExtractionObserver {
                    override fun record(event: OcrExtractionEvent) {
                        synchronized(events) { events += event }
                        if (event.stage == OcrExtractionStage.PAGE_RECOGNITION_STARTED) job.cancel()
                    }
                }
                result = manager.extract(file.absolutePath, observer)
            }
            job.join()
            assertTrue(job.isCancelled)
        }

        val stages = synchronized(events) { events.map { it.stage } }
        Log.i(Tag, "cancelled api=${Build.VERSION.SDK_INT} recognitionsStarted=${stages.count { it == OcrExtractionStage.PAGE_RECOGNITION_STARTED }}")
        assertNull(result)
        assertEquals(1, stages.count { it == OcrExtractionStage.PAGE_RECOGNITION_STARTED })
        assertFalse(stages.contains(OcrExtractionStage.PAGE_FAILED))
        assertFalse(stages.contains(OcrExtractionStage.PDF_OPEN_FAILED))
        assertFalse(stages.contains(OcrExtractionStage.EXTRACTION_DONE))

        // The renderer and file descriptor were released: the same file extracts again in full.
        val rerun = extract(file)
        report("after-cancellation", rerun)
        assertEquals(setOf(0, 1, 2), rerun.recognizedPages)
        assertTrue(rerun.result.coverage.isComplete)
    }

    private fun markerFlags(result: OcrExtractionResult): Array<Pair<String, Boolean>> = arrayOf(
        "hasControlMarker" to result.text.contains("CONTROL::"),
        "hasPerMille" to result.text.contains('‰'),
        "hasCedilla" to result.text.contains('¸'),
        "hasUmlautA" to result.text.contains('ä'),
        "hasUmlautU" to result.text.contains('ü'),
        "hasVisibleLine" to result.text.contains("Kundennummer")
    )

    private sealed interface Page {
        data class Native(val text: String) : Page
        data class Scanned(val text: String) : Page
        data object Blank : Page
    }

    private data class Run(
        val result: OcrExtractionResult,
        val recognitions: Int,
        val recognizedPages: Set<Int>,
        val millis: Long
    ) {
        val outcomes: List<OcrPageOutcome> = result.coverage.pages.map { it.outcome }
    }

    private fun extract(file: File): Run {
        val events = mutableListOf<OcrExtractionEvent>()
        val observer = object : OcrExtractionObserver {
            override fun record(event: OcrExtractionEvent) {
                synchronized(events) { events += event }
            }
        }
        val start = SystemClock.elapsedRealtime()
        val result = runBlocking { manager.extract(file.absolutePath, observer) }
        val millis = SystemClock.elapsedRealtime() - start
        val recognitions = synchronized(events) {
            events.filter { it.stage == OcrExtractionStage.PAGE_RECOGNITION_STARTED }
        }
        return Run(
            result = requireNotNull(result) { "extraction returned null" },
            recognitions = recognitions.size,
            recognizedPages = recognitions.mapNotNull { it.pageIndex }.toSet(),
            millis = millis
        )
    }

    private fun report(name: String, run: Run, vararg flags: Pair<String, Boolean>) {
        val coverage = run.result.coverage
        Log.i(
            Tag,
            "$name api=${Build.VERSION.SDK_INT} source=${run.result.source} " +
                "pages=${coverage.totalPages} native=${coverage.nativeTextPageCount} " +
                "ocrAttempted=${coverage.bitmapOcrAttemptedPageCount} " +
                "noText=${run.outcomes.count { it == OcrPageOutcome.OCR_NO_TEXT }} " +
                "failed=${coverage.failedPageIndices.size} skipped=${coverage.skippedPageIndices.size} " +
                "recognitions=${run.recognitions} recognizedPages=${run.recognizedPages.sorted()} " +
                "ms=${run.millis} " + flags.joinToString(" ") { "${it.first}=${it.second}" }
        )
    }

    private fun pageText(index: Int): String =
        "${token(index)} Rechnung Kundennummer Zahlungsziel Betrag Bankverbindung"

    private fun token(index: Int): String = "Seite ${index + 1}"

    private fun generatedPdf(pages: List<Page>): File {
        val document = PdfDocument()
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 14f
            isAntiAlias = true
        }
        pages.forEachIndexed { index, page ->
            val info = PdfDocument.PageInfo.Builder(PageWidth, PageHeight, index + 1).create()
            val pdfPage = document.startPage(info)
            when (page) {
                is Page.Native -> pdfPage.canvas.drawText(page.text, 50f, 80f, paint)
                is Page.Scanned -> pdfPage.canvas.drawBitmap(
                    scannedImage(page.text),
                    null,
                    Rect(0, 0, PageWidth, PageHeight),
                    null
                )
                Page.Blank -> Unit
            }
            document.finishPage(pdfPage)
        }
        val file = newFile()
        file.outputStream().use(document::writeTo)
        document.close()
        return file
    }

    /** Text drawn into pixels only, so the page has no text layer. */
    private fun scannedImage(text: String): Bitmap {
        val bitmap = Bitmap.createBitmap(PageWidth * 2, PageHeight * 2, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 28f
            isAntiAlias = true
        }
        canvas.drawText(text, 100f, 160f, paint)
        return bitmap
    }

    /** How the handcrafted page's umlaut line is damaged. */
    private enum class Damage {
        /** No umlaut line: nothing on the page is encoding evidence. */
        NONE,

        /** MacRomanEncoding over Latin-1 bytes: the drawn glyphs and the text layer both show ‰ and ¸. */
        GLYPHS_AND_TEXT,

        /** WinAnsiEncoding draws ä and ü, but a ToUnicode map names them ‰ and ¸ in the text layer. */
        UNICODE_MAP_ONLY
    }

    /**
     * One text page written by hand: two visible Helvetica lines, the marker drawn with text render
     * mode 3 (invisible) and, unless [damage] is NONE, a line of three umlaut words in font F2.
     * Blank pages without a text layer may come before and after it.
     */
    private fun handcraftedPdf(damage: Damage, blankPagesBefore: Int = 0, blankPagesAfter: Int = 0): File {
        val content = buildString {
            append("BT /F1 12 Tf 0 Tr 50 780 Td (Rechnung Kundennummer Zahlungsziel Betrag) Tj ET\n")
            append("BT /F1 12 Tf 0 Tr 50 760 Td (Bankverbindung Postfach Vertragsnummer Beitrag) Tj ET\n")
            append("BT /F1 12 Tf 3 Tr 50 740 Td (<===[CONTROL::NEWPAGE00H]===>) Tj ET\n")
            if (damage != Damage.NONE) {
                append("BT /F2 12 Tf 0 Tr 50 720 Td (Gl").append(latin1(0xE4)).append("ubiger M")
                    .append(latin1(0xFC)).append("nchen Vorst").append(latin1(0xE4)).append("nde) Tj ET\n")
            }
        }
        // Objects 1-6 are fixed; blank pages follow from object 7 and the content stream comes last.
        val blankIds = (0 until blankPagesBefore + blankPagesAfter).map { 7 + it }
        val contentId = 7 + blankIds.size
        val kids = (blankIds.take(blankPagesBefore) + 3 + blankIds.drop(blankPagesBefore))
            .joinToString(" ") { "$it 0 R" }
        val damagedFont = when (damage) {
            Damage.UNICODE_MAP_ONLY -> "/Encoding /WinAnsiEncoding /ToUnicode 6 0 R"
            else -> "/Encoding /MacRomanEncoding"
        }
        val unicodeMap = "/CIDInit /ProcSet findresource begin 12 dict begin begincmap\n" +
            "/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def\n" +
            "/CMapName /Adobe-Identity-UCS def /CMapType 2 def\n" +
            "1 begincodespacerange <00> <FF> endcodespacerange\n" +
            "1 beginbfrange <20> <7E> <0020> endbfrange\n" +
            "2 beginbfchar <E4> <2030> <FC> <00B8> endbfchar\n" +
            "endcmap CMapName currentdict /CMap defineresource pop end end"
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [$kids] /Count ${1 + blankIds.size} >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PageWidth $PageHeight] " +
                "/Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents $contentId 0 R >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica $damagedFont >>",
            "<< /Length ${unicodeMap.length} >>\nstream\n$unicodeMap\nendstream"
        ) + blankIds.map {
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PageWidth $PageHeight] /Resources << >> >>"
        } + "<< /Length ${content.length} >>\nstream\n$content\nendstream"
        val out = StringBuilder("%PDF-1.4\n")
        val offsets = objects.mapIndexed { index, body ->
            val offset = out.length
            out.append("${index + 1} 0 obj\n").append(body).append("\nendobj\n")
            offset
        }
        val xref = out.length
        out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { out.append(String.format(Locale.ROOT, "%010d 00000 n \n", it)) }
        out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n")
        out.append("%").append("%EOF\n")
        val file = newFile()
        file.writeBytes(out.toString().toByteArray(Charsets.ISO_8859_1))
        return file
    }

    private fun latin1(code: Int): String = code.toChar().toString()

    private fun newFile(): File =
        File.createTempFile("ocr-coverage-", ".pdf", context.cacheDir).also { files += it }

    private companion object {
        const val Tag = "OcrPageCoverage"
        const val NativeTextApi = 35
        const val BitmapOcrBudget = 40
        const val PageWidth = 595
        const val PageHeight = 842
    }
}
