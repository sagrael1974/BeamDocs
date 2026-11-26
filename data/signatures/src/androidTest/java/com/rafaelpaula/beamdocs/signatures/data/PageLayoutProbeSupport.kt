package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Debug
import android.os.SystemClock
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDPageTree
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Test-local page layout for the page tools R0 measurement (`docs/codex/PAGE_TOOLS_PLAN.md` -> R0).
 * It applies a K1 layout the way R2 plans to: the display order is a full permutation of source
 * indices and each source index may carry an extra quarter-turn added to its own `/Rotate`. Only
 * the page dictionaries and the page tree change; content streams, MediaBox and the text layer stay.
 *
 * This is not the production function. R2 owns that in `:data:signatures`; the probe exists so the
 * numbers that decide T1 and T3 come from the same PDFBox operations.
 */
internal object ProbePageLayout {

    /** Inheritable page attributes (PDF 32000-1, 7.7.3.4) pinned before a page leaves its parent. */
    private val inheritable = listOf(COSName.RESOURCES, COSName.MEDIA_BOX, COSName.CROP_BOX, COSName.ROTATE)

    /** Applies [order] (display position -> source index) and [extraRotation]; false when refused. */
    fun apply(document: PDDocument, order: List<Int>, extraRotation: Map<Int, Int>): Boolean {
        if (document.isEncrypted) return false
        val pageCount = document.numberOfPages
        require(order.size == pageCount && order.toSet() == (0 until pageCount).toSet()) { "not a full permutation" }
        require(extraRotation.values.all { it % 90 == 0 }) { "rotation must be a quarter turn" }
        val pages = (0 until pageCount).map { document.getPage(it) }
        pages.forEach(::pinInherited)
        extraRotation.forEach { (source, extra) ->
            val page = pages[source]
            page.rotation = Math.floorMod(page.rotation + extra, 360)
        }
        if (order != order.sorted()) {
            val root = document.pages.cosObject
            val kids = COSArray()
            order.forEach { source ->
                val dictionary = pages[source].cosObject
                dictionary.setItem(COSName.PARENT, root)
                kids.add(dictionary)
            }
            root.setItem(COSName.KIDS, kids)
            root.setItem(COSName.COUNT, COSInteger.get(pageCount.toLong()))
        }
        return true
    }

    private fun pinInherited(page: PDPage) {
        val dictionary = page.cosObject
        inheritable.forEach { key ->
            if (!dictionary.containsKey(key)) {
                PDPageTree.getInheritableAttribute(dictionary, key)?.let { dictionary.setItem(key, it) }
            }
        }
    }
}

/** How a fixture page is drawn: a scan-like JPEG page or a vector page with a text layer. */
internal enum class ProbePageKind { IMAGE, VECTOR }

/**
 * Synthetic fixtures for the R0 probe. Every page carries a vector marker block in its top-left
 * corner: red on [markedSource], black elsewhere, so a render shows which source page is in front
 * and which way it is turned. Generation runs before any timed step and spools to temp files.
 */
internal class PageLayoutFixtures(private val directory: File) {

    /** Scan-like page bytes, tuned once so 150 image pages land just under the 50 MB file limit. */
    val scanJpeg: ByteArray by lazy { tunedJpeg(TARGET_JPEG_BYTES) }

    fun write(kind: ProbePageKind, pageCount: Int, markedSource: Int = -1): File {
        val file = File.createTempFile("probe_${kind.name.lowercase()}_${pageCount}_", ".pdf", directory)
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { document ->
            repeat(pageCount) { index ->
                val page = PDPage(PDRectangle.A4)
                document.addPage(page)
                PDPageContentStream(document, page).use { stream ->
                    when (kind) {
                        ProbePageKind.IMAGE -> {
                            val image = JPEGFactory.createFromByteArray(document, scanJpeg)
                            stream.drawImage(image, 0f, 0f, PDRectangle.A4.width, PDRectangle.A4.height)
                        }
                        ProbePageKind.VECTOR -> writeTextLines(stream, index)
                    }
                    drawMarker(stream, red = index == markedSource)
                }
            }
            document.save(file)
        }
        return file
    }

    /** A page with the given size and `/Rotate`, optionally password-protected for the owner only. */
    fun writeShaped(size: PDRectangle, rotation: Int, encrypted: Boolean, pageCount: Int = 2): File {
        val file = File.createTempFile("probe_shape_", ".pdf", directory)
        writeBlankPdf(file, size, pageCount, rotation, encrypted)
        return file
    }

    /** Two pages whose MediaBox and `/Rotate` live only on the parent page tree node. */
    fun writeInherited(rotation: Int): File {
        val file = File.createTempFile("probe_inherited_", ".pdf", directory)
        PDDocument().use { document ->
            repeat(2) { index ->
                val page = PDPage(PDRectangle.A4)
                document.addPage(page)
                PDPageContentStream(document, page).use { drawMarker(it, red = index == 1) }
                page.cosObject.removeItem(COSName.MEDIA_BOX)
            }
            val root: COSDictionary = document.pages.cosObject
            root.setItem(COSName.MEDIA_BOX, PDRectangle.A4.cosArray)
            root.setInt(COSName.ROTATE, rotation)
            document.save(file)
        }
        return file
    }

    private fun writeTextLines(stream: PDPageContentStream, pageIndex: Int) {
        stream.beginText()
        stream.setFont(PDType1Font.HELVETICA, 10f)
        stream.setLeading(14f)
        stream.newLineAtOffset(56f, 760f)
        repeat(TEXT_LINES) { line ->
            stream.showText("Synthetic probe page ${pageIndex + 1} line ${line + 1} lorem ipsum dolor sit amet 0123456789")
            stream.newLine()
        }
        stream.endText()
    }

    private fun drawMarker(stream: PDPageContentStream, red: Boolean) {
        if (red) stream.setNonStrokingColor(1f, 0f, 0f) else stream.setNonStrokingColor(0f, 0f, 0f)
        stream.addRect(MARKER_INSET, PDRectangle.A4.height - MARKER_INSET - MARKER_SIZE, MARKER_SIZE, MARKER_SIZE)
        stream.fill()
    }

    /** A gray, noisy page with dark text-like bars, compressed at the quality closest below [target]. */
    private fun tunedJpeg(target: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(SCAN_WIDTH, SCAN_HEIGHT, Bitmap.Config.ARGB_8888)
        val random = Random(SEED)
        val pixels = IntArray(SCAN_WIDTH * SCAN_HEIGHT) {
            val level = (236 + random.nextGaussian() * NOISE_SIGMA).toInt().coerceIn(0, 255)
            Color.rgb(level, level, level)
        }
        bitmap.setPixels(pixels, 0, SCAN_WIDTH, 0, 0, SCAN_WIDTH, SCAN_HEIGHT)
        val canvas = Canvas(bitmap)
        val bar = Paint().apply { color = Color.rgb(40, 40, 40) }
        var y = 160f
        while (y < SCAN_HEIGHT - 160f) {
            canvas.drawRect(120f, y, 120f + random.nextInt(SCAN_WIDTH - 360), y + 18f, bar)
            y += 42f
        }
        var low = 10
        var high = 95
        var best = encode(bitmap, low)
        while (low <= high) {
            val quality = (low + high) / 2
            val bytes = encode(bitmap, quality)
            if (bytes.size <= target) {
                best = bytes
                low = quality + 1
            } else {
                high = quality - 1
            }
        }
        bitmap.recycle()
        return best
    }

    private fun encode(bitmap: Bitmap, quality: Int): ByteArray =
        ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        }

    companion object {
        const val MARKER_INSET = 36f
        const val MARKER_SIZE = 96f
        private const val TEXT_LINES = 48
        private const val SCAN_WIDTH = 1240
        private const val SCAN_HEIGHT = 1754
        private const val NOISE_SIGMA = 10.0
        private const val SEED = 20261126L

        /** 150 pages of this size stay below the 50 MB file limit with room for the PDF structure. */
        const val TARGET_JPEG_BYTES = 320 * 1024
    }
}

/** Peak Java heap and native heap in use while [block] runs, sampled every few milliseconds. */
internal class PeakMemory private constructor() {
    @Volatile var peakJavaBytes = 0L
        private set
    @Volatile var peakNativeBytes = 0L
        private set

    companion object {
        fun <T> measure(block: () -> T): Pair<T, PeakMemory> {
            val peak = PeakMemory()
            val runtime = Runtime.getRuntime()
            val running = AtomicBoolean(true)
            val sampler = Thread {
                while (running.get()) {
                    peak.peakJavaBytes = maxOf(peak.peakJavaBytes, runtime.totalMemory() - runtime.freeMemory())
                    peak.peakNativeBytes = maxOf(peak.peakNativeBytes, Debug.getNativeHeapAllocatedSize())
                    SystemClock.sleep(SAMPLE_MS)
                }
            }.apply { start() }
            try {
                return block() to peak
            } finally {
                running.set(false)
                sampler.join()
            }
        }

        private const val SAMPLE_MS = 5L
    }
}
