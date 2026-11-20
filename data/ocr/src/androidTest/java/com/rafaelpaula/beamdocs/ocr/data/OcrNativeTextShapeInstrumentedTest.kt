package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.ocr.OcrDocumentSource
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

private val ocrDispatchers = CoroutineDispatchers(main = Dispatchers.Main, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * What `PdfRenderer` native text extraction returns for layout shapes that decide how recognized
 * text reads in the viewer (design plan §3, Slice 16): column order, hyphenation, positioned words,
 * line separators and Polish/German letters. This characterizes the platform, it does not endorse
 * it: one text content per page with CRLF between lines and no bounds, columns in content-stream
 * order, text on one baseline merged into one line, and a soft hyphen returned as `-`. None of that
 * can be undone later without geometry, so the viewer shows it as extracted. All text is synthetic;
 * the log escapes every character outside printable ASCII.
 */
@RunWith(AndroidJUnit4::class)
class OcrNativeTextShapeInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = OcrManager(PrivacyLogger(), ocrDispatchers)
    private val files = mutableListOf<File>()

    @After
    fun deleteFiles() {
        files.forEach(File::delete)
    }

    @Test
    fun twoColumnsDrawnRowByRowMergeIntoOneLinePerRow() {
        val file = handcraftedPdf(
            line(50, 780, "Links Eins Rechnung") + line(320, 780, "Rechts Eins Betrag") +
                line(50, 760, "Links Zwei Konto") + line(320, 760, "Rechts Zwei Datum")
        )
        assertNativeLines(
            "columns-row-by-row",
            file,
            listOf("Links Eins Rechnung Rechts Eins Betrag", "Links Zwei Konto Rechts Zwei Datum")
        )
    }

    @Test
    fun twoColumnsDrawnColumnByColumnKeepStreamOrder() {
        val file = handcraftedPdf(
            line(50, 780, "Links Eins Rechnung") + line(50, 760, "Links Zwei Konto") +
                line(320, 780, "Rechts Eins Betrag") + line(320, 760, "Rechts Zwei Datum")
        )
        assertNativeLines(
            "columns-column-by-column",
            file,
            listOf("Links Eins Rechnung", "Links Zwei Konto", "Rechts Eins Betrag", "Rechts Zwei Datum")
        )
    }

    @Test
    fun aRightColumnDrawnFirstIsReadFirst() {
        val file = handcraftedPdf(
            line(320, 780, "Rechts Eins Betrag") + line(320, 760, "Rechts Zwei Datum") +
                line(50, 780, "Links Eins Rechnung") + line(50, 760, "Links Zwei Konto")
        )
        assertNativeLines(
            "columns-right-first",
            file,
            listOf("Rechts Eins Betrag", "Rechts Zwei Datum", "Links Eins Rechnung", "Links Zwei Konto")
        )
    }

    @Test
    fun softAndHardHyphensAtLineEndsBothReturnAHyphen() {
        val file = handcraftedPdf(
            line(50, 780, "Zahlungs" + latin1(0xAD)) + line(50, 760, "ziel Betrag Rechnung") +
                line(50, 740, "Kunden-") + line(50, 720, "nummer Konto Datum")
        )
        assertNativeLines(
            "hyphens",
            file,
            listOf("Zahlungs-", "ziel Betrag Rechnung", "Kunden-", "nummer Konto Datum")
        )
    }

    @Test
    fun polishAndGermanLettersSurviveExtraction() {
        val file = generatedPdf(listOf("Zażółć gęślą jaźń Rechnung", "Größe Straße Gläubiger"))
        assertNativeLines(
            "pl-de-letters",
            file,
            listOf("Zażółć gęślą jaźń Rechnung", "Größe Straße Gläubiger")
        )
    }

    @Test
    fun wordsSeparatedOnlyByPositioningGetASpace() {
        val file = handcraftedPdf("BT /F1 12 Tf 50 780 Td [(Rechnung) -3000 (Betrag) -300 (Konto)] TJ ET\n")
        assertEquals(listOf(listOf("Rechnung Betrag Konto")), nativeContents("positioned-words", file))
    }

    @Test
    fun linesInsideOneTextObjectAreSeparatedByCrlf() {
        val file = handcraftedPdf("BT /F1 12 Tf 50 780 Td (Erste Zeile) Tj 0 -20 Td (Zweite Zeile) Tj ET\n")
        assertEquals(listOf(listOf("Erste Zeile\r\nZweite Zeile")), nativeContents("one-text-object", file))
    }

    @Test
    fun eachPageHasItsOwnSingleTextContent() {
        val file = generatedPdf(listOf("Seite Eins Rechnung"), listOf("Seite Zwei Betrag"))
        assertEquals(
            listOf(listOf("Seite Eins Rechnung"), listOf("Seite Zwei Betrag")),
            nativeContents("two-pages", file)
        )
    }

    /**
     * One page accepted as native text: the platform returns it as one CRLF-joined content and the
     * extraction result carries it as one block whose lines have no carriage return left.
     */
    private fun assertNativeLines(name: String, file: File, expectedLines: List<String>) {
        assertEquals(listOf(listOf(expectedLines.joinToString("\r\n"))), nativeContents(name, file))

        val result = requireNotNull(runBlocking { manager.extract(file.absolutePath) })
        val lines = result.blocks.single().lines.map { it.text }
        Log.i(Tag, "$name pipeline source=${result.source} blocks=${result.blocks.size} lines=${lines.size}")
        assertEquals(OcrDocumentSource.NATIVE_PDF_TEXT, result.source)
        assertEquals(expectedLines, lines)
        assertFalse(lines.any { '\r' in it })
    }

    private fun nativeContents(name: String, file: File): List<List<String>> {
        assumeTrue(Build.VERSION.SDK_INT >= NativeTextApi)
        if (Build.VERSION.SDK_INT < NativeTextApi) return emptyList()
        return readNativeContents(file).also { pages ->
            pages.forEachIndexed { pageIndex, contents ->
                contents.forEachIndexed { index, content ->
                    Log.i(Tag, "$name page=$pageIndex content=$index/${contents.size} text=${escape(content)}")
                }
            }
        }
    }

    @RequiresApi(NativeTextApi)
    private fun readNativeContents(file: File): List<List<String>> =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                (0 until renderer.pageCount).map { pageIndex ->
                    renderer.openPage(pageIndex).use { page ->
                        page.textContents.map { content ->
                            Log.i(Tag, "page=$pageIndex bounds=${content.bounds.size}")
                            content.text
                        }
                    }
                }
            }
        }

    private fun escape(text: String): String = buildString {
        text.forEach { char ->
            when {
                char == '\n' -> append("\\n")
                char == '\r' -> append("\\r")
                char.code in 0x20..0x7E -> append(char)
                else -> append(String.format(Locale.ROOT, "\\u%04X", char.code))
            }
        }
    }

    private fun line(x: Int, y: Int, text: String): String = "BT /F1 12 Tf $x $y Td ($text) Tj ET\n"

    private fun latin1(code: Int): String = code.toChar().toString()

    /** Each list is one page; each string one line drawn with an Android canvas font. */
    private fun generatedPdf(vararg pages: List<String>): File {
        val document = PdfDocument()
        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 14f
            isAntiAlias = true
        }
        pages.forEachIndexed { index, lines ->
            val info = PdfDocument.PageInfo.Builder(PageWidth, PageHeight, index + 1).create()
            val pdfPage = document.startPage(info)
            lines.forEachIndexed { lineIndex, text ->
                pdfPage.canvas.drawText(text, 50f, 80f + lineIndex * 24f, paint)
            }
            document.finishPage(pdfPage)
        }
        val file = newFile()
        file.outputStream().use(document::writeTo)
        document.close()
        return file
    }

    /** One page with Helvetica WinAnsiEncoding as F1 and [content] as its content stream. */
    private fun handcraftedPdf(content: String): File {
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PageWidth $PageHeight] " +
                "/Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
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

    private fun newFile(): File =
        File.createTempFile("ocr-shape-", ".pdf", context.cacheDir).also { files += it }

    private companion object {
        const val Tag = "OcrNativeShape"
        const val NativeTextApi = 35
        const val PageWidth = 595
        const val PageHeight = 842
    }
}
