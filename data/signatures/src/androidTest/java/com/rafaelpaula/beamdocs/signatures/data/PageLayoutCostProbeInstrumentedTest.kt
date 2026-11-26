package com.rafaelpaula.beamdocs.signatures.data

import android.app.ActivityManager
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock

/**
 * Measurement probe for page tools R0, not a gate (`docs/codex/PAGE_TOOLS_PLAN.md` -> R0, T1, T3).
 * It runs only with the runner argument `pageLayoutProbe=true`; every other run skips it:
 *
 * ```
 * gradlew :data:signatures:connectedDebugAndroidTest
 *   -Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.signatures.data.PageLayoutCostProbeInstrumentedTest
 *   -Pandroid.testInstrumentationRunnerArguments.pageLayoutProbe=true
 * ```
 *
 * Fixtures are generated here and deleted afterwards; nothing comes from or reaches the app's
 * library (this is the library test APK). The report holds counts, sizes and milliseconds only and
 * goes to the additional test output, which AGP pulls to
 * `data/signatures/build/outputs/connected_android_test_additional_output`. Numbers are recorded,
 * not enforced; the run fails only when the layout or the thumbnail is wrong or the T3 run dies.
 */
@RunWith(AndroidJUnit4::class)
class PageLayoutCostProbeInstrumentedTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val arguments = InstrumentationRegistry.getArguments()
    private lateinit var directory: File
    private lateinit var fixtures: PageLayoutFixtures

    @Before
    fun setUp() {
        assumeTrue(arguments.getString(PROBE_ARGUMENT) == "true")
        PDFBoxResourceLoader.init(context)
        directory = File(context.cacheDir, "page-layout-probe").apply {
            deleteRecursively()
            mkdirs()
        }
        fixtures = PageLayoutFixtures(directory)
    }

    @After
    fun tearDown() {
        if (::directory.isInitialized) directory.deleteRecursively()
    }

    /**
     * T1 and the cost part of T3: for image and vector fixtures of 1, 30 and 150 pages, the median of
     * [RUNS] timed runs after one warm-up. `rotate_save` turns one page and saves; `t1_base` is the
     * derived editing base: the last page moved to the front and turned, saved, and opened again.
     */
    @Test
    fun measureLayoutCost() {
        val report = StringBuilder(header("PAGE_LAYOUT_COST v1"))
        report.append("jpeg_page_kb=${fixtures.scanJpeg.size / 1024}\n")
        val t1 = mutableMapOf<String, Long>()
        for (kind in ProbePageKind.entries) {
            for (pageCount in PAGE_COUNTS) {
                val source = fixtures.write(kind, pageCount)
                val last = pageCount - 1
                report.append(
                    measure("rotate_save", kind, pageCount, source) { output ->
                        layoutAndSave(source, output, identity(pageCount), mapOf(last to 90))
                    }.line
                )
                val base = measure("t1_base", kind, pageCount, source) { output ->
                    layoutAndSave(source, output, listOf(last) + (0 until last), mapOf(last to 90))
                    assertEquals(pageCount, rendererPageCount(output))
                }
                report.append(base.line)
                if (pageCount == T1_PAGES) t1[kind.name.lowercase()] = base.medianMs
                source.delete()
            }
        }
        t1.forEach { (kind, median) ->
            val verdict = if (median <= T1_LIMIT_MS) "within" else "over"
            report.append("t1 kind=$kind pages=$T1_PAGES median_ms=$median limit_ms=$T1_LIMIT_MS verdict=$verdict\n")
        }
        publish("page-layout-cost.txt", report.toString())
    }

    /**
     * T3: a scan-like PDF of [MAX_PAGES] distinguishable pages just under the file limit. The red
     * marked page moves to the front and turns 90 degrees; the result is saved, opened again and
     * given a thumbnail by the production generator. The thumbnail must be landscape with the red
     * marker top right: the right page, turned clockwise.
     */
    @Test
    fun largeScanKeepsTheMovedTurnedPageInItsThumbnail() {
        val report = StringBuilder(header("PAGE_LAYOUT_T3 v1"))
        val marked = MAX_PAGES - 51
        val source = fixtures.write(ProbePageKind.IMAGE, MAX_PAGES, markedSource = marked)
        val output = File(directory, "t3_output.pdf")
        report.append("source_kb=${source.length() / 1024} limit_kb=${PdfProcessingPolicy.MAX_PDF_FILE_BYTES / 1024}\n")
        assertTrue("fixture must stay within the file limit", PdfProcessingPolicy.isWithinFileSizeLimit(source.length()))

        val stages = linkedMapOf<String, Long>()
        var thumbnailPath: String? = null
        var failure: String? = null
        val order = listOf(marked) + (0 until MAX_PAGES).filter { it != marked }
        try {
            val (_, peak) = PeakMemory.measure {
                timed(stages, "load") { PDDocument.load(source) }.use { document ->
                    timed(stages, "layout") { assertTrue(ProbePageLayout.apply(document, order, mapOf(marked to 90))) }
                    timed(stages, "save") { document.save(output) }
                }
                timed(stages, "reopen") { assertEquals(MAX_PAGES, rendererPageCount(output)) }
                thumbnailPath = timed(stages, "thumbnail") {
                    PdfFileManager(context, PrivacyLogger(), Clock.systemUTC()).generateThumbnail(output.absolutePath)
                }
            }
            report.append("peak_java_mb=${peak.peakJavaBytes.mb()} peak_native_mb=${peak.peakNativeBytes.mb()}\n")
        } catch (error: OutOfMemoryError) {
            failure = "out_of_memory"
        }
        stages.forEach { (stage, ms) -> report.append("stage=$stage ms=$ms\n") }
        report.append("total_ms=${stages.values.sum()} output_kb=${output.length() / 1024}\n")

        val thumbnail = thumbnailPath?.let { path -> BitmapFactory.decodeFile(path).also { File(path).delete() } }
        val red = thumbnail?.boundsOf { r, g, b -> r > 150 && g < 100 && b < 100 }
        val landscape = thumbnail != null && thumbnail.width > thumbnail.height
        val redTopRight = thumbnail != null && red != null &&
            (red.left + red.right) / 2f > thumbnail.width / 2f && (red.top + red.bottom) / 2f < thumbnail.height / 2f
        report.append("failure=${failure ?: "none"} thumbnail=${thumbnail != null} landscape=$landscape red_top_right=$redTopRight\n")
        thumbnail?.recycle()
        publish("page-layout-t3.txt", report.toString())

        assertNull("T3 run failed", failure)
        assertTrue("thumbnail must exist", thumbnailPath != null)
        assertTrue("thumbnail must show the moved page turned clockwise", landscape && redTopRight)
    }

    /**
     * The fixtures R0 names, through the same layout: a true landscape page, a page that already has
     * `/Rotate 90`, four quarter turns, an owner-password file (refused, never rastered) and pages
     * whose MediaBox and `/Rotate` are inherited from the page tree. Content streams and MediaBox stay.
     */
    @Test
    fun layoutKeepsContentAndGeometryOnShapedPages() {
        val report = StringBuilder(header("PAGE_LAYOUT_SHAPES v1"))

        val landscape = fixtures.writeShaped(PDRectangle(842f, 595f), rotation = 0, encrypted = false)
        report.append(shapeRow("landscape_plus_90", landscape, extra = 90, expectedRotation = 90))

        val rotated = fixtures.writeShaped(PDRectangle.A4, rotation = 90, encrypted = false)
        report.append(shapeRow("rotate90_plus_90", rotated, extra = 90, expectedRotation = 180))

        val turned = fixtures.writeShaped(PDRectangle.A4, rotation = 90, encrypted = false)
        repeat(4) { turnFirstPage(turned, 90) }
        val fullTurn = PDDocument.load(turned).use { it.getPage(0).rotation }
        report.append("case=four_quarter_turns rotation=$fullTurn expected=90 ok=${fullTurn == 90}\n")

        val encrypted = fixtures.writeShaped(PDRectangle.A4, rotation = 0, encrypted = true)
        val refused = PDDocument.load(encrypted).use { !ProbePageLayout.apply(it, identity(2), mapOf(0 to 90)) }
        report.append("case=owner_password refused=$refused ok=$refused\n")

        val inherited = fixtures.writeInherited(rotation = 90)
        val inheritedOutput = File(directory, "inherited_output.pdf")
        layoutAndSave(inherited, inheritedOutput, listOf(1, 0), emptyMap())
        val (rotations, boxes) = PDDocument.load(inheritedOutput).use { document ->
            (0 until 2).map { document.getPage(it).rotation } to (0 until 2).map { document.getPage(it).mediaBox.height }
        }
        val firstPage = renderPage(inheritedOutput, 0)
        val markedFirst = firstPage.boundsOf { r, g, b -> r > 150 && g < 100 && b < 100 } != null
        firstPage.recycle()
        val inheritedOk = rotations == listOf(90, 90) && boxes.all { it == PDRectangle.A4.height } && markedFirst
        report.append("case=inherited_attributes rotations=$rotations marked_first=$markedFirst ok=$inheritedOk\n")
        publish("page-layout-shapes.txt", report.toString())

        assertTrue(report.toString(), report.lines().filter { it.startsWith("case=") }.all { it.endsWith("ok=true") })
    }

    private fun shapeRow(case: String, source: File, extra: Int, expectedRotation: Int): String {
        val output = File(directory, "${case}_output.pdf")
        val (contentBefore, boxBefore) = PDDocument.load(source).use { pageFacts(it).let { (bytes, box, _) -> bytes to box } }
        layoutAndSave(source, output, identity(2), mapOf(0 to extra))
        val (contentAfter, boxAfter, rotation) = PDDocument.load(output).use(::pageFacts)
        val ok = rotation == expectedRotation && contentBefore.contentEquals(contentAfter) && boxBefore == boxAfter
        return "case=$case rotation=$rotation content_same=${contentBefore.contentEquals(contentAfter)} " +
            "mediabox_same=${boxBefore == boxAfter} ok=$ok\n"
    }

    /** The first page's content stream bytes, MediaBox and effective rotation. */
    private fun pageFacts(document: PDDocument): Triple<ByteArray, String, Int> {
        val page = document.getPage(0)
        return Triple(page.contents.use { it.readBytes() }, page.mediaBox.toString(), page.rotation)
    }

    private fun turnFirstPage(file: File, extra: Int) {
        val turned = File(directory, "turn_tmp.pdf")
        layoutAndSave(file, turned, identity(2), mapOf(0 to extra))
        turned.copyTo(file, overwrite = true)
        turned.delete()
    }

    private fun layoutAndSave(source: File, output: File, order: List<Int>, extra: Map<Int, Int>) {
        PDDocument.load(source).use { document ->
            assertTrue("layout refused", ProbePageLayout.apply(document, order, extra))
            document.save(output)
        }
    }

    private class Measured(val line: String, val medianMs: Long)

    private fun measure(op: String, kind: ProbePageKind, pageCount: Int, source: File, run: (File) -> Unit): Measured {
        val output = File(directory, "${op}_output.pdf")
        run(output)
        output.delete()
        var peakJava = 0L
        var peakNative = 0L
        var outputBytes = 0L
        val times = (1..RUNS).map {
            val start = SystemClock.elapsedRealtime()
            val (_, peak) = PeakMemory.measure { run(output) }
            val elapsed = SystemClock.elapsedRealtime() - start
            peakJava = maxOf(peakJava, peak.peakJavaBytes)
            peakNative = maxOf(peakNative, peak.peakNativeBytes)
            outputBytes = output.length()
            output.delete()
            elapsed
        }.sorted()
        val median = times[times.size / 2]
        return Measured(
            "row op=$op kind=${kind.name.lowercase()} pages=$pageCount src_kb=${source.length() / 1024} " +
                "out_kb=${outputBytes / 1024} median_ms=$median min_ms=${times.first()} max_ms=${times.last()} " +
                "peak_java_mb=${peakJava.mb()} peak_native_mb=${peakNative.mb()}\n",
            median
        )
    }

    private fun <T> timed(stages: MutableMap<String, Long>, stage: String, block: () -> T): T {
        val start = SystemClock.elapsedRealtime()
        return block().also { stages[stage] = SystemClock.elapsedRealtime() - start }
    }

    private fun rendererPageCount(pdf: File): Int =
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { it.pageCount }
        }

    private fun header(name: String): String {
        val activity = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return "$name sdk=${Build.VERSION.SDK_INT} model=${Build.MODEL.replace(' ', '_')} " +
            "heap_max_mb=${Runtime.getRuntime().maxMemory().mb()} memory_class_mb=${activity.memoryClass} " +
            "commit=${arguments.getString("gitCommit") ?: "unavailable"}\n"
    }

    private fun publish(name: String, report: String) {
        val dir = arguments.getString("additionalTestOutputDir") ?: return
        File(dir, name).writeText(report)
    }

    private fun identity(pageCount: Int) = (0 until pageCount).toList()

    private fun Long.mb(): Long = this / (1024L * 1024L)

    private companion object {
        const val PROBE_ARGUMENT = "pageLayoutProbe"
        const val RUNS = 5
        const val T1_PAGES = 30
        const val T1_LIMIT_MS = 500L
        val MAX_PAGES = PdfProcessingPolicy.MAX_PDF_PAGES
        val PAGE_COUNTS = listOf(1, T1_PAGES, MAX_PAGES)
    }
}
