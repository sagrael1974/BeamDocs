package com.rafaelpaula.beamdocs.ocr.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeAlign
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeCase
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeColumn
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeLine
import com.rafaelpaula.beamdocs.testutils.common.quality.ImageSmokeTemplate
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityMatchKey
import java.io.File
import java.security.MessageDigest
import java.util.Random
import kotlin.math.roundToInt

/**
 * The image smoke generator of the quality plan (slice 8). It draws one contract fixture onto an
 * A4 page, either as PDF text or as pixels only, and writes the PDF to a file the test deletes.
 * Nothing it produces is kept in the repository or packaged into an APK; the template, rendering
 * and seed reproduce a page.
 *
 * Layout: the first line in bold at 15 pt, the fixture's declared title in bold at 20 pt, every
 * other line at 11 pt, one column from the left margin. A template with
 * [ImageSmokeTemplate.titleBottomOnPage] moves the whole column so the title ends there. A template
 * with its own [ImageSmokeTemplate.layout] is drawn line by line as that layout says instead.
 */
internal class OcrImageQualityPages(private val font: OcrImageQualityFont) {

    fun write(case: ImageSmokeCase, file: File) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(PageWidth, PageHeight, 1).create())
        if (case.rendering.isRaster) {
            val bitmap = raster(case)
            page.canvas.drawBitmap(bitmap, null, Rect(0, 0, PageWidth, PageHeight), Paint(Paint.FILTER_BITMAP_FLAG))
            bitmap.recycle()
        } else {
            drawLines(page.canvas, case, Color.BLACK)
        }
        document.finishPage(page)
        file.outputStream().use(document::writeTo)
        document.close()
    }

    private fun raster(case: ImageSmokeCase): Bitmap {
        val rendering = case.rendering
        val scale = requireNotNull(rendering.dpi) / PointsPerInch
        val width = (PageWidth * scale).roundToInt()
        val height = (PageHeight * scale).roundToInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(gray(rendering.backgroundGray))
        canvas.scale(scale, scale)
        canvas.rotate(rendering.rotationDegrees, PageWidth / 2f, PageHeight / 2f)
        drawLines(canvas, case, gray(rendering.foregroundGray))

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val levels = IntArray(pixels.size) { pixels[it] and 0xFF }
        repeat(BlurPasses) {
            boxBlur(levels, width, height, rendering.blurRadiusPx, horizontal = true)
            boxBlur(levels, width, height, rendering.blurRadiusPx, horizontal = false)
        }
        addNoise(levels, rendering.noiseSigma, Random(case.template.seed * 31 + rendering.ordinal))
        levels.forEachIndexed { index, level -> pixels[index] = gray(level) }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }

    private fun drawLines(canvas: Canvas, case: ImageSmokeCase, color: Int) {
        case.template.layout?.let { layout ->
            drawLayout(canvas, layout, color)
            return
        }
        val fixture = case.template.fixture
        val lines = fixture.text.lines().filter { it.isNotBlank() }
        val titleIndex = lines.indexOfFirst { QualityMatchKey.same(it, fixture.title) }
        val paints = lines.indices.map { index ->
            val isTitle = index == titleIndex
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = when {
                    isTitle -> TitleSize
                    index == 0 -> HeaderSize
                    else -> BodySize
                }
                typeface = if (isTitle || index == 0) font.bold else font.regular
            }
        }
        var next = TopMargin
        val baselines = paints.map { paint -> (next + paint.textSize * LineAdvance).also { next = it } }
        // A template that places its title moves every line by the same amount, keeping the layout.
        val shift = case.template.titleBottomOnPage?.let { bottom ->
            require(titleIndex >= 0) { "A placed title must be one of the template lines" }
            bottom * PageHeight - (baselines[titleIndex] + paints[titleIndex].fontMetrics.descent)
        } ?: 0f
        lines.forEachIndexed { index, line -> canvas.drawText(line, LeftMargin, baselines[index] + shift, paints[index]) }
    }

    private fun drawLayout(canvas: Canvas, layout: List<ImageSmokeLine>, color: Int) {
        var next = TopMargin
        val baselines = FloatArray(layout.size)
        layout.forEachIndexed { index, line ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = line.sizePt
                typeface = if (line.bold) font.bold else font.regular
            }
            val baseline = line.rowOf?.let { baselines[it] }
                ?: (next + line.gapBeforePt + line.sizePt * LineAdvance).also { next = it }
            baselines[index] = baseline
            val (left, right) = when (line.column) {
                ImageSmokeColumn.FULL -> LeftMargin to PageWidth - LeftMargin
                ImageSmokeColumn.LEFT -> LeftMargin to PageWidth / 2f - ColumnGutter / 2f
                ImageSmokeColumn.RIGHT -> PageWidth / 2f + ColumnGutter / 2f to PageWidth - LeftMargin
            }
            val width = paint.measureText(line.text)
            val x = when (line.align) {
                ImageSmokeAlign.LEFT -> left
                ImageSmokeAlign.CENTER -> (left + right - width) / 2f
                ImageSmokeAlign.RIGHT -> right - width
            }
            canvas.drawText(line.text, x, baseline, paint)
        }
    }

    /** One pass of a box blur over gray levels; two passes in each direction approximate a Gaussian. */
    private fun boxBlur(levels: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean) {
        if (radius <= 0) return
        val lines = if (horizontal) height else width
        val length = if (horizontal) width else height
        val buffer = IntArray(length)
        for (line in 0 until lines) {
            fun at(i: Int): Int = if (horizontal) line * width + i else i * width + line
            for (i in 0 until length) buffer[i] = levels[at(i)]
            var sum = 0
            for (i in -radius..radius) sum += buffer[i.coerceIn(0, length - 1)]
            for (i in 0 until length) {
                levels[at(i)] = sum / (2 * radius + 1)
                sum += buffer[(i + radius + 1).coerceAtMost(length - 1)] - buffer[(i - radius).coerceAtLeast(0)]
            }
        }
    }

    private fun addNoise(levels: IntArray, sigma: Float, random: Random) {
        if (sigma <= 0f) return
        for (i in levels.indices) {
            levels[i] = (levels[i] + random.nextGaussian() * sigma).roundToInt().coerceIn(0, 255)
        }
    }

    private fun gray(level: Int): Int = Color.rgb(level, level, level)

    companion object {
        const val PageWidth = 595
        const val PageHeight = 842
        private const val PointsPerInch = 72f
        private const val LeftMargin = 56f
        private const val TopMargin = 64f
        private const val HeaderSize = 15f
        private const val TitleSize = 20f
        private const val BodySize = 11f
        private const val LineAdvance = 1.7f
        private const val ColumnGutter = 24f
        private const val BlurPasses = 2
    }
}

/**
 * The page font, loaded from a named system file so the manifest can record which one it was.
 * [description] is the file name and the first 12 hex digits of its SHA-256, or `unavailable` with
 * the platform default when the file is missing.
 */
internal class OcrImageQualityFont private constructor(
    val regular: Typeface,
    val bold: Typeface,
    val description: String
) {
    companion object {
        private val candidates = listOf("/system/fonts/Roboto-Regular.ttf", "/system/fonts/RobotoStatic-Regular.ttf")

        fun load(): OcrImageQualityFont {
            val file = candidates.map(::File).firstOrNull { it.canRead() }
                ?: return OcrImageQualityFont(Typeface.DEFAULT, Typeface.DEFAULT_BOLD, "unavailable_platform_default")
            val regular = Typeface.Builder(file).setWeight(400).build()
            val bold = Typeface.Builder(file).setWeight(700).build()
            return OcrImageQualityFont(regular, bold, "${file.name}_sha256_${sha256(file).take(12)}")
        }

        private fun sha256(file: File): String =
            MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
    }
}
