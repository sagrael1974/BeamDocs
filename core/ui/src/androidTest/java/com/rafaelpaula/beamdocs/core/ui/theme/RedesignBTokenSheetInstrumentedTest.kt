package com.rafaelpaula.beamdocs.core.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.theme.RedesignBTokenSheet.hex
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Redesign B token sheet on the emulator `BeamDocs_D1` (F4b AC1-AC3, AC6, AC7). Synthetic content
 * only. [RedesignBTokenSheet.build] lays a sheet out as a list of drawing elements and
 * [RedesignBTokenSheet.draw] paints that list, so the assertions below read the list and the decoded
 * PNG of what was painted. Every variant is checked before `manifest.json` is written, last: a failed
 * run leaves a directory without a manifest, which the host script `scripts/qa/pull_token_sheet.py`
 * refuses. The expected colours, styles and radii come from `RedesignBColor`, `RedesignBType` and
 * `RedesignBRadius`, not from the sheet's own items. The HEAD SHA of the run comes from the
 * instrumentation argument `beamdocsSheetSha`.
 */
@RunWith(AndroidJUnit4::class)
class RedesignBTokenSheetInstrumentedTest {
    private val problems = mutableListOf<String>()

    @Test
    fun twelveSheetsAreCompleteDistinctAndDrawnCorrectly() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val sha = InstrumentationRegistry.getArguments().getString("beamdocsSheetSha") ?: "unspecified"
        val output = File(context.getExternalFilesDir(null), OUTPUT_DIRECTORY)
        output.deleteRecursively()
        assertTrue("cannot create $output", output.mkdirs())
        assertTrue("$output is not empty after clearing", output.listFiles().orEmpty().isEmpty())
        val files = JSONArray()
        val bodyLargeWidths = mutableMapOf<String, MutableMap<Int, Float>>()
        RedesignBTokenSheet.variants.forEach { variant ->
            val model = RedesignBTokenSheet.build(context, variant)
            checkLayout(model)
            checkSampleScale(model, bodyLargeWidths)
            val image = RedesignBTokenSheet.draw(model)
            val file = File(output, variant.fileName)
            file.outputStream().use { assertTrue("PNG encoder failed for ${variant.name}", image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)) }
            image.asAndroidBitmap().recycle()
            val decoded = BitmapFactory.decodeFile(file.path)
            if (decoded == null) {
                problems += "${variant.name}: $file cannot be decoded"
            } else {
                checkPixels(model, decoded)
                files.put(JSONObject().put("name", variant.fileName).put("mode", if (variant.dark) "dark" else "light").put("language", variant.language)
                    .put("fontScale", variant.fontScale.toDouble()).put("width", decoded.width).put("height", decoded.height).put("sha256", sha256(file)))
                decoded.recycle()
            }
            checkShapesMatchTheCanvas(model)
        }
        bodyLargeWidths.forEach { (group, widths) ->
            val ordered = listOf(100, 150, 200).map { widths[it] }
            if (ordered.any { it == null } || ordered[0]!! >= ordered[1]!! || ordered[1]!! >= ordered[2]!!) {
                problems += "$group: body-large sample width must grow strictly with the font scale, measured $ordered"
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
        assertTrue("12 PNGs expected in $output", output.listFiles().orEmpty().size == 12 && files.length() == 12)
        File(output, "manifest.json").writeText(
            JSONObject().put("sha", sha).put("runId", UUID.randomUUID().toString()).put("files", files).toString(2)
        )
    }

    private fun nonHeading(model: SheetModel, section: SheetSection) = model.items.filter { it.section == section && !it.heading }

    /** AC1 (sections and counts) and AC2 (nothing cut off or overlapping). */
    private fun checkLayout(model: SheetModel) {
        val v = model.variant.name
        val colors = if (model.variant.dark) RedesignBColor.dark else RedesignBColor.light
        val folders = if (model.variant.dark) RedesignBColor.folderDark else RedesignBColor.folderLight
        val derivedColors = RedesignBDerivedTokens.forMode(model.variant.dark).count { it.path.startsWith("colors.") || it.path.startsWith("folders.") }
        mapOf(
            SheetSection.HEADER to 1, SheetSection.DERIVED to derivedColors, SheetSection.ROLES to colors.size, SheetSection.FOLDERS to folders.size,
            SheetSection.TYPOGRAPHY to 16, SheetSection.RADII to 14, SheetSection.SHAPES to 8, SheetSection.END to 1
        ).forEach { (section, expected) ->
            val actual = nonHeading(model, section).size
            if (actual != expected) problems += "$v: section $section has $actual elements, expected $expected"
        }
        val bounds = Rect(0f, 0f, model.widthPx.toFloat(), model.heightPx.toFloat())
        model.items.forEach { item ->
            val c = item.cell
            if (c.left < bounds.left || c.top < bounds.top || c.right > bounds.right || c.bottom > bounds.bottom) problems += "$v: cell of ${item.id} leaves the image"
            item.boxes.forEach { if (!contains(c, it.rect)) problems += "$v: box ${it.name} of ${item.id} leaves its cell" }
            item.texts.forEach {
                if (!contains(c, it.bounds)) problems += "$v: text ${it.id} of ${item.id} ${it.bounds} leaves its cell $c"
                if (it.layout.didOverflowWidth || it.layout.didOverflowHeight) problems += "$v: text ${it.id} of ${item.id} overflows"
            }
        }
        val cells = model.items.map { it.id to it.cell }
        for (i in cells.indices) for (j in i + 1 until cells.size) {
            if (cells[i].second.overlaps(cells[j].second)) problems += "$v: cells of ${cells[i].first} and ${cells[j].first} overlap"
        }
    }

    private fun contains(outer: Rect, inner: Rect) =
        inner.left >= outer.left - 0.5f && inner.top >= outer.top - 0.5f && inner.right <= outer.right + 0.5f && inner.bottom <= outer.bottom + 0.5f

    /** AC1: the sample is in the variant's language, drawn at the variant's scale, and wider at a larger scale. */
    private fun checkSampleScale(model: SheetModel, widths: MutableMap<String, MutableMap<Int, Float>>) {
        val v = model.variant
        nonHeading(model, SheetSection.TYPOGRAPHY).forEach { item ->
            val sample = item.texts.first { it.id == "sample" }
            val expectedStart = if (v.language == "pl") "Zażółć gęślą jaźń" else "Größenänderung"
            if (!sample.text.startsWith(expectedStart)) problems += "${v.name}: ${item.id} sample is not in ${v.language}: ${sample.text}"
            if (sample.layout.layoutInput.density.fontScale != v.fontScale) problems += "${v.name}: ${item.id} sample drawn at font scale ${sample.layout.layoutInput.density.fontScale}"
            if (item.id == "type:body-large") {
                widths.getOrPut("${if (v.dark) "dark" else "light"}-${v.language}") { mutableMapOf() }[v.percent] = sample.layout.multiParagraph.maxIntrinsicWidth
            }
        }
    }

    /** AC1 (PNG size, free pixel, end marker) and AC3 (derived colours as drawn). */
    private fun checkPixels(model: SheetModel, png: Bitmap) {
        val v = model.variant
        val dark = v.dark
        if (png.width != 824 || png.height != model.heightPx) problems += "${v.name}: PNG is ${png.width}x${png.height}, expected 824x${model.heightPx}"
        val background = resolve(dark, "background").toArgb()
        if (png.getPixel(2, 2) != background) problems += "${v.name}: free pixel is ${png.getPixel(2, 2).toUInt().toString(16)}, expected background ${hex(Color(background))}"
        val end = nonHeading(model, SheetSection.END).single().cell
        val primary = resolve(dark, "primary").toArgb()
        if (png.getPixel(end.center.x.toInt(), end.center.y.toInt()) != primary) problems += "${v.name}: end marker is not drawn in primary"
        val expected = RedesignBDerivedTokens.forMode(dark).map { it.path }.sorted()
        val derived = model.items.filter { it.derivedPath != null }
        if (derived.map { it.derivedPath!! }.sorted() != expected) {
            val drawn = derived.map { it.derivedPath!! }
            problems += "${v.name}: derived tokens missing ${expected - drawn.toSet()}, unexpected or repeated ${drawn - expected.toSet()}"
        }
        derived.filter { it.derivedOrigin == RedesignBDerivedTokens.Origin.F1 }.forEach { item ->
            val bg = resolve(dark, item.info.getValue("bgRole") as String).toArgb()
            val content = resolve(dark, item.info.getValue("contentRole") as String).toArgb()
            val tlo = item.box("tlo").rect
            val at = png.getPixel(tlo.left.toInt() + 2, tlo.top.toInt() + 2)
            if (at != bg) problems += "${v.name}: ${item.derivedPath} area tlo is ${at.toUInt().toString(16)}, expected ${hex(Color(bg))} (${item.info["bgRole"]})"
            if (!hasColor(png, item.box("tresc").rect, content)) problems += "${v.name}: ${item.derivedPath} area tresc has no pixel ${hex(Color(content))} (${item.info["contentRole"]})"
        }
        checkLabels(model)
    }

    /** AC3 for F2 and F3: the labelled value is the one the sample was drawn with and the one in the token object. */
    private fun checkLabels(model: SheetModel) {
        val v = model.variant.name
        model.items.filter { it.derivedOrigin == RedesignBDerivedTokens.Origin.F2 }.forEach { item ->
            val name = item.info["style"] as String
            val label = item.texts.first { it.id == "label" }.text
            val drawn = item.texts.first { it.id == "sample" }.layout.layoutInput.style.lineHeight.value
            val expected = styles().getValue(name).lineHeight.value
            val labelled = LABEL_STYLE.find(label)?.groupValues?.get(2)?.toFloat()
            if (labelled != expected || drawn != expected) problems += "$v: $name label '$label' / drawn lineHeight $drawn / token $expected"
        }
        model.items.filter { it.id.startsWith("radius:") }.forEach { item ->
            val name = item.id.removePrefix("radius:")
            val drawn = item.info["radiusDp"] as Float
            val label = item.texts.first { it.id == "label" }.text
            val expected = radii().getValue(name)
            val labelled = LABEL_RADIUS.find(label)?.groupValues?.get(1)?.toFloat()
            if (labelled != expected || drawn != expected || item.box("rect").radiusDp != expected) problems += "$v: radius $name label '$label' / drawn $drawn / token $expected"
            if ((item.derivedOrigin != null) != (name == "sm" || name == "md")) problems += "$v: radius $name has the wrong derived mark"
        }
    }

    /** AC6: the real shape and the canvas path of each pair are the same size and nearly the same pixels. */
    private fun checkShapesMatchTheCanvas(model: SheetModel) {
        val v = model.variant.name
        listOf("sunny-96", "sunny-120x80", "squircle-48", "squircle-56").forEach { pair ->
            val code = model.items.firstOrNull { it.id == "shape:$pair" }
            val canvas = model.items.firstOrNull { it.id == "canvas:$pair" }
            if (code == null || canvas == null) {
                problems += "$v: pair $pair is missing its ${if (code == null) "shape" else "canvas"} element"
                return@forEach
            }
            val field = code.box("field").rect
            if (field.size != canvas.box("field").rect.size) problems += "$v: $pair fields differ in size"
            val a = mask(code.paths.single(), field)
            val b = mask(canvas.paths.single(), canvas.box("field").rect)
            val canvasPixels = b.count { it }
            val different = a.indices.count { a[it] != b[it] }
            if (different > canvasPixels / 100) problems += "$v: $pair differs from the canvas in $different of $canvasPixels pixels (more than 1%)"
            if (pair.startsWith("sunny")) {
                val w = field.width.toInt()
                val xs = a.indices.filter { a[it] }.map { it % w }
                val ys = a.indices.filter { a[it] }.map { it / w }
                val side = minOf(field.width, field.height)
                val cx = (xs.min() + xs.max() + 1) / 2f
                val cy = (ys.min() + ys.max() + 1) / 2f
                if (abs(cx - field.width / 2f) > 2f || abs(cy - field.height / 2f) > 2f || abs((xs.max() - xs.min() + 1) - side) > 4f) {
                    problems += "$v: $pair is not the centred ${side}px square in its field (bounds ${xs.min()}..${xs.max()} x ${ys.min()}..${ys.max()})"
                }
            }
        }
    }

    /** Pixels of [field] covered (alpha at least 0.5) by the path alone, drawn on a transparent bitmap. */
    private fun mask(path: SheetPath, field: Rect): BooleanArray {
        val w = field.width.toInt()
        val h = field.height.toInt()
        val image = ImageBitmap(w, h)
        CanvasDrawScope().draw(Density(RedesignBTokenSheet.DENSITY), LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) {
            translate(-field.left, -field.top) { drawPath(path.path, Color.Black) }
        }
        val pixels = IntArray(w * h)
        image.asAndroidBitmap().getPixels(pixels, 0, w, 0, 0, w, h)
        return BooleanArray(w * h) { (pixels[it] ushr 24) >= 128 }
    }

    private fun hasColor(png: Bitmap, r: Rect, argb: Int): Boolean {
        val w = r.width.toInt()
        val h = r.height.toInt()
        val pixels = IntArray(w * h)
        png.getPixels(pixels, 0, w, r.left.toInt(), r.top.toInt(), w, h)
        return pixels.any { it == argb }
    }

    private fun resolve(dark: Boolean, role: String): Color {
        if (role.startsWith("folder:")) {
            val (_, name, part) = role.split(":")
            val pair = (if (dark) RedesignBColor.folderDark else RedesignBColor.folderLight).getValue(name)
            return if (part == "container") pair.first else pair.second
        }
        return (if (dark) RedesignBColor.dark else RedesignBColor.light).getValue(role)
    }

    private fun styles(): Map<String, TextStyle> = RedesignBType.typography.let {
        mapOf(
            "screen-title" to RedesignBType.screenTitle,
            "display-large" to it.displayLarge, "display-medium" to it.displayMedium, "display-small" to it.displaySmall,
            "headline-large" to it.headlineLarge, "headline-medium" to it.headlineMedium, "headline-small" to it.headlineSmall,
            "title-large" to it.titleLarge, "title-medium" to it.titleMedium, "title-small" to it.titleSmall,
            "body-large" to it.bodyLarge, "body-medium" to it.bodyMedium, "body-small" to it.bodySmall,
            "label-large" to it.labelLarge, "label-medium" to it.labelMedium, "label-small" to it.labelSmall
        )
    }

    private fun radii(): Map<String, Float> = RedesignBRadius.let {
        mapOf(
            "compact-action" to it.compactAction, "sm" to it.sm, "md" to it.md, "lg" to it.lg, "sheet" to it.sheet, "xl" to it.xl,
            "pill" to it.pill, "bottom-shell" to it.bottomShell, "bottom-shell-inner" to it.bottomShellInner,
            "withoutTokenToday.document-row" to it.documentRow, "withoutTokenToday.input-field" to it.inputField,
            "withoutTokenToday.search-field" to it.searchField, "withoutTokenToday.bento-tile" to it.bentoTile,
            "withoutTokenToday.preview-container" to it.previewContainer
        ).mapValues { (_, dp) -> dp.value }
    }

    private fun sha256(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val OUTPUT_DIRECTORY = "redesign-b-token-sheet"
        val LABEL_STYLE = Regex("""(\d+)/(\d+) sp""")
        val LABEL_RADIUS = Regex(""" (\d+) dp""")
    }
}
