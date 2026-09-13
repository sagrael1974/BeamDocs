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
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionEvent
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionObserver
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionStage
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import java.io.File
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the real `PdfRenderer -> ML Kit` path does before Slice 16c (design plan §3, 16b), on
 * synthetic PDFs built here. Each case records the selected source, the covered pages, how many
 * recognitions ran and how long extraction took. The log line carries counts and flags only,
 * never recognized text.
 */
@RunWith(AndroidJUnit4::class)
class OcrManagerBaselineInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = OcrManager(PrivacyLogger())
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

        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT, run.result.source)
        assertEquals(0, run.recognitions)
        assertTrue(run.result.text.contains(token(2)))
    }

    @Test
    fun oneBlankPageBetweenNativePages() {
        val run = extract(generatedPdf(listOf(Page.Native(pageText(0)), Page.Blank, Page.Native(pageText(2)))))
        report("native-blank-native", run)

        // Baseline: the blank page sends both native neighbours through bitmap OCR as well.
        assertEquals(OcrExtractionSource.OCR, run.result.source)
        assertEquals(setOf(0, 1, 2), run.recognizedPages)
    }

    @Test
    fun oneScannedPageNextToANativePage() {
        val run = extract(generatedPdf(listOf(Page.Native(pageText(0)), Page.Scanned(pageText(1)))))
        report("native-scanned", run, "hasScannedToken" to run.result.text.contains(token(1)))

        // Baseline: the page without a text layer sends the native page through OCR too.
        assertEquals(OcrExtractionSource.OCR, run.result.source)
        assertEquals(setOf(0, 1), run.recognizedPages)
    }

    @Test
    fun fortyOnePagesWithABlankFirstPage() {
        val pages = listOf(Page.Blank) + (1..40).map { Page.Native(pageText(it)) }
        val run = extract(generatedPdf(pages))
        report(
            "blank-then-40-native",
            run,
            "hasPage40Token" to run.result.text.contains(token(39)),
            "hasPage41Token" to run.result.text.contains(token(40))
        )

        // Baseline: native text of 40 pages is discarded and OCR stops after the first 40 pages.
        assertEquals(OcrExtractionSource.OCR, run.result.source)
        assertEquals(40, run.result.pageCount)
        assertEquals(41, run.result.documentPageCount)
        assertEquals((0 until 40).toSet(), run.recognizedPages)
        assertFalse(run.result.text.contains(token(40)))
    }

    @Test
    fun invisibleMarkerAndMacRomanFontOnANativePage() {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        val run = extract(handcraftedPdf(withBlankSecondPage = false))
        report("handcrafted-native", run, *markerFlags(run.result))

        // Native extraction returns text drawn invisibly and the glyphs the declared encoding names.
        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT, run.result.source)
        assertTrue(run.result.text.contains("CONTROL::"))
        assertTrue(run.result.text.contains('‰'))
        assertTrue(run.result.text.contains("Kundennummer"))
    }

    @Test
    fun invisibleMarkerAndMacRomanFontThroughBitmapOcr() {
        val run = extract(handcraftedPdf(withBlankSecondPage = true))
        report("handcrafted-ocr", run, *markerFlags(run.result))

        // Bitmap OCR reads only what is painted: no invisible marker.
        assertEquals(OcrExtractionSource.OCR, run.result.source)
        assertFalse(run.result.text.contains("CONTROL::"))
        assertTrue(run.result.text.contains("Kundennummer"))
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
    )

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
        val result = run.result
        Log.i(
            Tag,
            "$name api=${Build.VERSION.SDK_INT} source=${result.source} " +
                "fallback=${result.sourceReport.fallbackReason} " +
                "pages=${result.pageCount}/${result.documentPageCount} truncated=${result.wasTruncated} " +
                "successful=${result.successfulPages} failed=${result.failedPages} " +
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

    /**
     * One page written by hand: two visible Helvetica lines, the marker drawn with text render
     * mode 3 (invisible), and a line in a Helvetica declared as MacRomanEncoding whose bytes are
     * Latin-1 umlauts. An optional blank second page sends the document to bitmap OCR.
     */
    private fun handcraftedPdf(withBlankSecondPage: Boolean): File {
        val content = buildString {
            append("BT /F1 12 Tf 0 Tr 50 780 Td (Rechnung Kundennummer Zahlungsziel Betrag) Tj ET\n")
            append("BT /F1 12 Tf 0 Tr 50 760 Td (Bankverbindung Postfach Vertragsnummer Beitrag) Tj ET\n")
            append("BT /F1 12 Tf 3 Tr 50 740 Td (<===[CONTROL::NEWPAGE00H]===>) Tj ET\n")
            append("BT /F2 12 Tf 0 Tr 50 720 Td (Gl").append(latin1(0xE4)).append("ubiger M")
                .append(latin1(0xFC)).append("nchen Vorst").append(latin1(0xE4)).append("nde) Tj ET\n")
        }
        val kids = if (withBlankSecondPage) "3 0 R 6 0 R" else "3 0 R"
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [$kids] /Count ${if (withBlankSecondPage) 2 else 1} >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PageWidth $PageHeight] " +
                "/Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 7 0 R >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /MacRomanEncoding >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PageWidth $PageHeight] /Resources << >> >>",
            "<< /Length ${content.length} >>\nstream\n$content\nendstream"
        )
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
        File.createTempFile("ocr-baseline-", ".pdf", context.cacheDir).also { files += it }

    private companion object {
        const val Tag = "OcrBaseline"
        const val NativeTextApi = 35
        const val PageWidth = 595
        const val PageHeight = 842
    }
}
