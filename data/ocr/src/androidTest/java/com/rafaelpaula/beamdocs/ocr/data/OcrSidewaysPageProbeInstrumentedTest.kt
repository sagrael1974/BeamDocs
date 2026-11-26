package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCase
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeEvaluation
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeRendering
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityMatchKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.roundToInt

private val sidewaysDispatchers = CoroutineDispatchers(main = Dispatchers.Main, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * Measurement probe for page tools R0 (P5), not a gate (`docs/codex/PAGE_TOOLS_PLAN.md` -> R0).
 * It asks how much OCR a page scanned sideways loses against the same page upright, which is what
 * a re-OCR after the user turns the page (P5-b, not approved) could win back. P5-a keeps OCR on the
 * source, so this measures today's quality on sideways scans; it changes nothing.
 *
 * Runs only with the runner argument `ocrSidewaysProbe=true`. Each contract image smoke template
 * (synthetic, one invoice and one bank page per language) is drawn as a clean raster, rendered once
 * to pixels, and written three ways from those same pixels: upright on a portrait page, turned 90
 * degrees clockwise and 90 degrees counter-clockwise on a landscape page. A sideways page that the
 * user turns back renders to the upright pixels (a quarter turn is a lossless pixel permutation), so
 * the upright row stands for "after rotation". Every variant goes through the production
 * [OcrManager]. The report holds ids, counts and milliseconds only, in the additional test output.
 */
@RunWith(AndroidJUnit4::class)
class OcrSidewaysPageProbeInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private val manager = OcrManager(PrivacyLogger(), sidewaysDispatchers)

    private enum class Variant(val quarterTurns: Int) { UPRIGHT(0), SIDEWAYS_CW(1), SIDEWAYS_CCW(3) }

    private class Row(
        val variant: Variant,
        val lines: Int,
        val linesTotal: Int,
        val title: Boolean?,
        val digitLines: Int,
        val digitLinesTotal: Int,
        val millis: Long
    )

    @Test
    fun sidewaysScansAgainstUprightScans() {
        assumeTrue(arguments.getString(PROBE_ARGUMENT) == "true")
        val pages = OcrImageQualityPages(OcrImageQualityFont.load())
        val directory = File(context.cacheDir, "ocr-sideways-probe").apply {
            deleteRecursively()
            mkdirs()
        }
        val report = StringBuilder(
            "OCR_SIDEWAYS v1 sdk=${Build.VERSION.SDK_INT} model=${Build.MODEL.replace(' ', '_')} " +
                "commit=${arguments.getString("gitCommit") ?: "unavailable"}\n"
        )
        val rows = mutableListOf<Row>()
        try {
            contractTemplates().forEach { case ->
                val drawn = File(directory, "drawn.pdf").also { pages.write(case, it) }
                val pixels = renderPixels(drawn)
                drawn.delete()
                Variant.entries.forEach { variant ->
                    val file = File(directory, "${variant.name.lowercase()}.pdf")
                    writeTurned(pixels, variant.quarterTurns, file)
                    val row = read(case, variant, file)
                    file.delete()
                    rows += row
                    report.append(
                        "row case=${case.id} variant=${variant.name.lowercase()} lines=${row.lines}/${row.linesTotal} " +
                            "title=${row.title ?: "none"} digit_lines=${row.digitLines}/${row.digitLinesTotal} ms=${row.millis}\n"
                    )
                }
                pixels.recycle()
            }
        } finally {
            directory.deleteRecursively()
        }
        Variant.entries.forEach { variant ->
            val group = rows.filter { it.variant == variant }
            val titled = group.mapNotNull { it.title }
            report.append(
                "summary variant=${variant.name.lowercase()} cases=${group.size} " +
                    "lines=${group.sumOf { it.lines }}/${group.sumOf { it.linesTotal }} " +
                    "titles=${titled.count { it }}/${titled.size} " +
                    "digit_lines=${group.sumOf { it.digitLines }}/${group.sumOf { it.digitLinesTotal }} " +
                    "median_ms=${group.map { it.millis }.sorted().let { it[it.size / 2] }}\n"
            )
        }
        arguments.getString("additionalTestOutputDir")?.let { dir -> File(dir, REPORT_FILE).writeText(report.toString()) }
    }

    /** The two contract templates per language: drawn by the default layout, title at the top. */
    private fun contractTemplates(): List<ImageSmokeCase> =
        ImageSmokeCorpus.templates
            .filter { it.layout == null && it.titleBottomOnPage == null && ContractId.matches(it.id) }
            .map { ImageSmokeCase(it, ImageSmokeRendering.RASTER_CLEAN) }

    private fun read(case: ImageSmokeCase, variant: Variant, file: File): Row {
        val start = SystemClock.elapsedRealtime()
        val text = runBlocking { manager.extract(file.absolutePath) }?.text.orEmpty()
        val millis = SystemClock.elapsedRealtime() - start
        val fixture = case.template.fixture
        val digitLines = fixture.text.lines().map { it.trim() }.filter { line -> line.any(Char::isDigit) }
        return Row(
            variant = variant,
            lines = ImageSmokeEvaluation.linesRecovered(fixture, text),
            linesTotal = ImageSmokeEvaluation.linesTotal(fixture),
            title = fixture.title?.let { QualityMatchKey.contains(text, it) },
            digitLines = digitLines.count { QualityMatchKey.contains(text, it) },
            digitLinesTotal = digitLines.size,
            millis = millis
        )
    }

    /** The drawn page as pixels at [RENDER_DPI], on white, as the scanner would have captured it. */
    private fun renderPixels(pdf: File): Bitmap =
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.openPage(0).use { page ->
                    val scale = RENDER_DPI / POINTS_PER_INCH
                    Bitmap.createBitmap(
                        (page.width * scale).roundToInt(),
                        (page.height * scale).roundToInt(),
                        Bitmap.Config.ARGB_8888
                    ).also { bitmap ->
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }

    /** [pixels] turned by [quarterTurns] clockwise, filling a page whose shape follows the turn. */
    private fun writeTurned(pixels: Bitmap, quarterTurns: Int, file: File) {
        val turned = if (quarterTurns == 0) {
            pixels
        } else {
            Bitmap.createBitmap(pixels, 0, 0, pixels.width, pixels.height, Matrix().apply { postRotate(90f * quarterTurns) }, false)
        }
        val portrait = quarterTurns % 2 == 0
        val width = if (portrait) OcrImageQualityPages.PageWidth else OcrImageQualityPages.PageHeight
        val height = if (portrait) OcrImageQualityPages.PageHeight else OcrImageQualityPages.PageWidth
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(width, height, 1).create())
        page.canvas.drawBitmap(turned, null, Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
        document.finishPage(page)
        file.outputStream().use(document::writeTo)
        document.close()
        if (turned !== pixels) turned.recycle()
    }

    private companion object {
        const val PROBE_ARGUMENT = "ocrSidewaysProbe"
        const val REPORT_FILE = "ocr-sideways.txt"
        const val RENDER_DPI = 200f
        const val POINTS_PER_INCH = 72f
        val ContractId = Regex("^image_[a-z]+_(invoice|bank)$")
    }
}
