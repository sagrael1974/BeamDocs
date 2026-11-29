package com.rafaelpaula.beamdocs.core.ui.theme

import android.content.Context
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.rafaelpaula.beamdocs.core.ui.theme.RedesignBDerivedTokens.Entry
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

internal enum class SheetSection { HEADER, DERIVED, ROLES, FOLDERS, TYPOGRAPHY, RADII, SHAPES, END }

/** One of the 12 sheets: mode, language and font scale (set on the drawing `Density` only). */
internal class SheetVariant(val dark: Boolean, val language: String, val fontScale: Float) {
    val percent = (fontScale * 100).roundToInt()
    val name = "${if (dark) "dark" else "light"}-$language-$percent"
    val fileName = "redesign-b-token-sheet-$name.png"
}

/** A filled and/or outlined rectangle; the outline is drawn inside [rect]. A box with neither is a named area only. */
internal class SheetBox(
    val name: String, val rect: Rect, val fill: Color?, val stroke: Color? = null, val strokePx: Float = 0f, val radiusDp: Float = 0f
)

internal class SheetText(val id: String, val layout: TextLayoutResult, val topLeft: Offset) {
    val text: String get() = layout.layoutInput.text.text
    val bounds = Rect(
        topLeft.x, topLeft.y,
        topLeft.x + ceil((0 until layout.lineCount).maxOf { layout.getLineRight(it) }), topLeft.y + layout.size.height
    )
}

internal class SheetPath(val name: String, val path: Path, val field: Rect, val fill: Color, val stroke: Color, val strokePx: Float)

/** One drawing element: everything [RedesignBTokenSheet.draw] paints for it is in this object. */
internal class SheetItem(
    val id: String, val section: SheetSection, val cell: Rect, val heading: Boolean = false,
    val boxes: List<SheetBox> = emptyList(), val texts: List<SheetText> = emptyList(), val paths: List<SheetPath> = emptyList(),
    val derivedPath: String? = null, val derivedOrigin: RedesignBDerivedTokens.Origin? = null, val info: Map<String, Any> = emptyMap()
) {
    fun box(name: String): SheetBox = boxes.first { it.name == name }
}

internal class SheetModel(val variant: SheetVariant, val widthPx: Int, val heightPx: Int, val background: Color, val items: List<SheetItem>)

/**
 * The Redesign B token sheet (F4b): every colour, folder, style, radius and shape of `RedesignB*` drawn
 * off screen at 412 dp and a fixed density of 2.0, with the font scale on the drawing `Density` as in F2.
 * [build] lays the sheet out as a list of [SheetItem]; [draw] paints exactly that list, so the tests
 * assert on what reached the bitmap. Headings and samples are literals (Polish and German), not resources.
 */
internal object RedesignBTokenSheet {
    const val WIDTH_DP = 412
    const val DENSITY = 2f
    const val PL = "Zażółć gęślą jaźń: Dokumenty, umowy i gwarancje 0123456789"
    const val DE = "Größenänderung ÄÖÜ äöüß: Rechtsschutzversicherungsunterlagen 0123456789"

    val variants: List<SheetVariant> = listOf(false, true).flatMap { dark ->
        listOf("pl", "de").flatMap { language -> listOf(1f, 1.5f, 2f).map { SheetVariant(dark, language, it) } }
    }

    fun hex(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

    fun build(context: Context, variant: SheetVariant): SheetModel = SheetBuilder(context, variant).build()

    fun draw(model: SheetModel): ImageBitmap {
        val image = ImageBitmap(model.widthPx, model.heightPx)
        val size = Size(model.widthPx.toFloat(), model.heightPx.toFloat())
        CanvasDrawScope().draw(Density(DENSITY, model.variant.fontScale), LayoutDirection.Ltr, Canvas(image), size) {
            drawRect(model.background)
            model.items.forEach { drawItem(it) }
        }
        return image
    }

    fun DrawScope.drawItem(item: SheetItem) {
        item.boxes.forEach { box ->
            val r = box.rect
            val radius = CornerRadius(min(box.radiusDp * DENSITY, min(r.width, r.height) / 2f))
            box.fill?.let { drawRoundRect(it, r.topLeft, r.size, radius) }
            box.stroke?.let {
                val half = box.strokePx / 2f
                drawRoundRect(it, Offset(r.left + half, r.top + half), Size(r.width - box.strokePx, r.height - box.strokePx), radius, Stroke(box.strokePx))
            }
        }
        item.paths.forEach {
            drawPath(it.path, it.fill)
            drawPath(it.path, it.stroke, style = Stroke(it.strokePx))
        }
        item.texts.forEach { drawText(it.layout, topLeft = it.topLeft) }
    }
}

private enum class Kind { BG, CONTENT, OUTLINE }

private class Partner(val kind: Kind, val role: String)

/** For each derived role: the partner it is read with, taken from its purpose in `docs/design.md`. */
private val PARTNERS: Map<String, Partner> = mapOf(
    "surface-dim" to Partner(Kind.BG, "on-surface"), "surface-highest" to Partner(Kind.BG, "on-surface"),
    "surface-lowest" to Partner(Kind.BG, "on-surface"), "surface-bright" to Partner(Kind.BG, "on-surface"),
    "surface-alt" to Partner(Kind.BG, "on-surface"),
    "text-muted" to Partner(Kind.CONTENT, "surface"), "text-disabled" to Partner(Kind.CONTENT, "surface"),
    "primary-label" to Partner(Kind.CONTENT, "surface"), "badge-deadline-content" to Partner(Kind.CONTENT, "surface"),
    "outline-strong" to Partner(Kind.OUTLINE, "surface"), "focused-border" to Partner(Kind.OUTLINE, "surface"),
    "overdue-card-outline" to Partner(Kind.OUTLINE, "surface"),
    "secondary" to Partner(Kind.BG, "on-secondary"), "on-secondary" to Partner(Kind.CONTENT, "secondary"),
    "success" to Partner(Kind.BG, "on-success"), "on-success" to Partner(Kind.CONTENT, "success"),
    "success-container" to Partner(Kind.BG, "on-success-container"), "on-success-container" to Partner(Kind.CONTENT, "success-container"),
    "warning" to Partner(Kind.CONTENT, "warning-container"), "on-error" to Partner(Kind.CONTENT, "error"),
    "inverse-primary" to Partner(Kind.CONTENT, "inverse-surface"), "primary-pressed" to Partner(Kind.BG, "on-primary"),
    "snackbar-message" to Partner(Kind.CONTENT, "snackbar-container"), "snackbar-action" to Partner(Kind.CONTENT, "snackbar-container"),
    "snackbar-dismiss" to Partner(Kind.CONTENT, "snackbar-container"),
    "last-scan-tile-container" to Partner(Kind.BG, "last-scan-tile-content"),
    "last-scan-tile-content" to Partner(Kind.CONTENT, "last-scan-tile-container"),
    "favorites-counter-container" to Partner(Kind.BG, "favorites-counter-content"),
    "favorites-counter-content" to Partner(Kind.CONTENT, "favorites-counter-container"),
    "overdue-pill-container" to Partner(Kind.BG, "overdue-pill-content"), "overdue-pill-content" to Partner(Kind.CONTENT, "overdue-pill-container")
)

/** A cell that has been measured but not placed: [make] is given the final cell rectangle of its row. */
private class Pending(val height: Float, val make: (Rect) -> SheetItem)

private class SheetBuilder(context: Context, private val variant: SheetVariant) {
    private val d = RedesignBTokenSheet.DENSITY
    private val colors = if (variant.dark) RedesignBColor.dark else RedesignBColor.light
    private val folders = if (variant.dark) RedesignBColor.folderDark else RedesignBColor.folderLight
    private val type = RedesignBType.typography
    private val measurer = TextMeasurer(createFontFamilyResolver(context), Density(d, variant.fontScale), LayoutDirection.Ltr)
    private val width = RedesignBTokenSheet.WIDTH_DP * d
    private val pad = 12 * d
    private val gap = 8 * d
    private val cellPad = 8 * d
    private val inner = width - 2 * pad
    private val background = colors.getValue("background")
    private val ink = colors.getValue("on-surface")
    private val items = mutableListOf<SheetItem>()
    private var y = pad

    private fun pl(pl: String, de: String) = if (variant.language == "pl") pl else de
    private fun hex(c: Color) = RedesignBTokenSheet.hex(c)

    private fun measure(text: String, style: TextStyle, color: Color, maxWidth: Float): TextLayoutResult = measurer.measure(
        AnnotatedString(text), style.copy(color = color, localeList = LocaleList(variant.language)),
        constraints = Constraints(maxWidth = floor(maxWidth).toInt())
    )

    private fun text(id: String, layout: TextLayoutResult, left: Float, top: Float) = SheetText(id, layout, Offset(left, top))

    private fun cellBox(cell: Rect) = SheetBox("cell", cell, colors.getValue("surface"), colors.getValue("outline-variant"), d)

    private fun place(row: List<Pending>, columns: Int = row.size) {
        val height = row.maxOf { it.height }
        val w = (inner - gap * (columns - 1)) / columns
        row.forEachIndexed { i, p ->
            val left = pad + i * (w + gap)
            items += p.make(Rect(left, y, left + w, y + height))
        }
        y += height + gap
    }

    private fun placeGrid(cells: List<Pending>, columns: Int = 2) = cells.chunked(columns).forEach { place(it, columns) }

    private fun heading(section: SheetSection, label: String) {
        val layout = measure(label, type.titleLarge, ink, inner)
        place(listOf(Pending(layout.size.height.toFloat()) { cell ->
            SheetItem("heading:${section.name.lowercase()}", section, cell, heading = true, texts = listOf(text("title", layout, cell.left, cell.top)))
        }))
    }

    fun build(): SheetModel {
        header()
        heading(SheetSection.DERIVED, pl("Do potwierdzenia (derived)", "Zu bestätigen (derived)"))
        RedesignBDerivedTokens.forMode(variant.dark).filter { it.path.startsWith("colors.") || it.path.startsWith("folders.") }
            .forEach { place(listOf(derivedColor(it))) }
        heading(SheetSection.ROLES, pl("Wszystkie role koloru", "Alle Farbrollen"))
        placeGrid(colors.keys.map { roleCell(it) })
        heading(SheetSection.FOLDERS, pl("Foldery", "Ordner"))
        placeGrid(folders.keys.map { folderCell(it) })
        heading(SheetSection.TYPOGRAPHY, pl("Typografia", "Typografie"))
        styles().forEach { (name, style) -> place(listOf(typographyCell(name, style))) }
        heading(SheetSection.RADII, pl("Promienie", "Radien"))
        placeGrid(radii().map { (name, dp) -> radiusCell(name, dp) })
        heading(SheetSection.SHAPES, pl("Kształty: kod i płótno", "Formen: Code und Entwurf"))
        shapePairs()
        endMarker()
        return SheetModel(variant, width.toInt(), ceil(y - gap + pad).toInt(), background, items)
    }

    private fun header() {
        val label = "${if (variant.dark) "Ciemny" else "Jasny"} · ${variant.language.uppercase()} · ${variant.percent} %"
        val layout = measure(label, type.headlineSmall, ink, inner - 2 * cellPad)
        place(listOf(Pending(layout.size.height + 2 * cellPad) { cell ->
            SheetItem("header", SheetSection.HEADER, cell, boxes = listOf(cellBox(cell)), texts = listOf(text("title", layout, cell.left + cellPad, cell.top + cellPad)))
        }))
    }

    /** A colour under `derived (F1)`: a `tło` area with a `treść` area on it, in the token's own pair. */
    private fun derivedColor(entry: Entry): Pending {
        val key = entry.path.substringAfterLast('.')
        val bgRole: String
        val contentRole: String
        val kind: Kind
        val bg: Color
        val content: Color
        if (entry.path.startsWith("folders.")) {
            kind = Kind.BG
            bgRole = "folder:$key:container"
            contentRole = "folder:$key:ink"
            bg = folders.getValue(key).first
            content = folders.getValue(key).second
        } else {
            val partner = PARTNERS.getValue(key)
            kind = partner.kind
            bgRole = if (kind == Kind.BG) key else partner.role
            contentRole = if (kind == Kind.BG) partner.role else key
            bg = colors.getValue(bgRole)
            content = colors.getValue(contentRole)
        }
        val boxPad = 12 * d
        val boxWidth = inner - 2 * cellPad
        val sample = if (kind == Kind.OUTLINE) null else measure("Aa Bb 0123 ${pl("próbka", "Probe")}", type.titleMedium, content, boxWidth - 2 * boxPad)
        val areaHeight = sample?.size?.height?.toFloat() ?: (36 * d)
        val boxHeight = areaHeight + 2 * boxPad
        val details = listOf(
            "key" to measure(entry.path, type.labelLarge, ink, boxWidth),
            "pair" to measure(
                "${pl("tło", "Hintergrund")} $bgRole ${hex(bg)} · ${pl("treść", "Inhalt")} $contentRole ${hex(content)}",
                type.labelSmall, colors.getValue("on-surface-variant"), boxWidth
            ),
            "origin" to measure("derived (${entry.origin})", type.labelSmall, colors.getValue("primary-label"), boxWidth)
        )
        val height = cellPad + boxHeight + gap + details.sumOf { it.second.size.height } + cellPad
        return Pending(height) { cell ->
            val tlo = Rect(cell.left + cellPad, cell.top + cellPad, cell.right - cellPad, cell.top + cellPad + boxHeight)
            val tresc = Rect(tlo.left + boxPad, tlo.top + boxPad, tlo.right - boxPad, tlo.bottom - boxPad)
            var top = tlo.bottom + gap
            val texts = details.map { (id, layout) -> text(id, layout, cell.left + cellPad, top).also { top += layout.size.height } } +
                listOfNotNull(sample?.let { text("sample", it, tresc.left, tresc.top) })
            SheetItem(
                "derived:${entry.path}", SheetSection.DERIVED, cell,
                boxes = listOf(
                    cellBox(cell), SheetBox("tlo", tlo, bg),
                    SheetBox("tresc", tresc, null, if (kind == Kind.OUTLINE) content else null, if (kind == Kind.OUTLINE) 3 * d else 0f)
                ),
                texts = texts, derivedPath = entry.path, derivedOrigin = entry.origin,
                info = mapOf("kind" to kind.name, "bgRole" to bgRole, "contentRole" to contentRole)
            )
        }
    }

    private fun roleCell(key: String): Pending {
        val swatchWidth = 32 * d
        val layout = measure("$key\n${hex(colors.getValue(key))}", type.labelSmall, ink, inner / 2 - gap / 2 - 2 * cellPad - swatchWidth - gap)
        return Pending(layout.size.height + 2 * cellPad) { cell ->
            SheetItem(
                "role:$key", SheetSection.ROLES, cell,
                boxes = listOf(
                    cellBox(cell),
                    SheetBox("swatch", Rect(cell.left + cellPad, cell.top + cellPad, cell.left + cellPad + swatchWidth, cell.bottom - cellPad), colors.getValue(key), colors.getValue("outline"), d)
                ),
                texts = listOf(text("label", layout, cell.left + cellPad + swatchWidth + gap, cell.top + cellPad)),
                info = mapOf("role" to key)
            )
        }
    }

    private fun folderCell(name: String): Pending {
        val (container, content) = folders.getValue(name)
        val layout = measure("$name\n${hex(container)} / ${hex(content)}", type.labelLarge, content, inner / 2 - gap / 2 - 2 * cellPad)
        return Pending(layout.size.height + 2 * cellPad) { cell ->
            SheetItem(
                "folder:$name", SheetSection.FOLDERS, cell,
                boxes = listOf(SheetBox("cell", cell, container, colors.getValue("outline-variant"), d)),
                texts = listOf(text("label", layout, cell.left + cellPad, cell.top + cellPad)),
                info = mapOf("container" to container, "ink" to content)
            )
        }
    }

    private fun styles(): List<Pair<String, TextStyle>> = listOf(
        "screen-title" to RedesignBType.screenTitle,
        "display-large" to type.displayLarge, "display-medium" to type.displayMedium, "display-small" to type.displaySmall,
        "headline-large" to type.headlineLarge, "headline-medium" to type.headlineMedium, "headline-small" to type.headlineSmall,
        "title-large" to type.titleLarge, "title-medium" to type.titleMedium, "title-small" to type.titleSmall,
        "body-large" to type.bodyLarge, "body-medium" to type.bodyMedium, "body-small" to type.bodySmall,
        "label-large" to type.labelLarge, "label-medium" to type.labelMedium, "label-small" to type.labelSmall
    )

    /** The label's `size/lineHeight` is read back from the style that draws the sample. */
    private fun typographyCell(name: String, style: TextStyle): Pending {
        val derived = RedesignBDerivedTokens.entries.firstOrNull { it.path == "typography.$name.lineHeight" }
        val width = inner - 2 * cellPad
        val label = measure(
            "$name ${style.fontSize.value.roundToInt()}/${style.lineHeight.value.roundToInt()} sp" + (derived?.let { " · lineHeight derived (${it.origin})" } ?: ""),
            type.labelSmall, if (derived != null) colors.getValue("primary-label") else colors.getValue("on-surface-variant"), width
        )
        val sample = measure(if (variant.language == "pl") RedesignBTokenSheet.PL else RedesignBTokenSheet.DE, style, ink, width)
        return Pending(2 * cellPad + label.size.height + sample.size.height) { cell ->
            SheetItem(
                "type:$name", SheetSection.TYPOGRAPHY, cell, boxes = listOf(cellBox(cell)),
                texts = listOf(
                    text("label", label, cell.left + cellPad, cell.top + cellPad),
                    text("sample", sample, cell.left + cellPad, cell.top + cellPad + label.size.height)
                ),
                derivedPath = derived?.path, derivedOrigin = derived?.origin, info = mapOf("style" to name)
            )
        }
    }

    private fun radii(): List<Pair<String, Float>> = RedesignBRadius.let {
        listOf(
            "compact-action" to it.compactAction, "sm" to it.sm, "md" to it.md, "lg" to it.lg, "sheet" to it.sheet, "xl" to it.xl,
            "pill" to it.pill, "bottom-shell" to it.bottomShell, "bottom-shell-inner" to it.bottomShellInner,
            "withoutTokenToday.document-row" to it.documentRow, "withoutTokenToday.input-field" to it.inputField,
            "withoutTokenToday.search-field" to it.searchField, "withoutTokenToday.bento-tile" to it.bentoTile,
            "withoutTokenToday.preview-container" to it.previewContainer
        ).map { (name, dp) -> name to dp.value }
    }

    private fun radiusCell(name: String, radiusDp: Float): Pending {
        val derived = RedesignBDerivedTokens.entries.firstOrNull { it.path == "rounded.$name" }
        val label = measure(
            "$name ${radiusDp.roundToInt()} dp" + (derived?.let { " · derived (${it.origin})" } ?: ""),
            type.labelSmall, if (derived != null) colors.getValue("primary-label") else ink, inner / 2 - gap / 2 - 2 * cellPad
        )
        val rectHeight = 40 * d
        return Pending(2 * cellPad + rectHeight + gap + label.size.height) { cell ->
            val rect = Rect(cell.left + cellPad, cell.top + cellPad, cell.right - cellPad, cell.top + cellPad + rectHeight)
            SheetItem(
                "radius:$name", SheetSection.RADII, cell,
                boxes = listOf(cellBox(cell), SheetBox("rect", rect, colors.getValue("primary-container"), colors.getValue("primary"), 2 * d, radiusDp)),
                texts = listOf(text("label", label, cell.left + cellPad, rect.bottom + gap)),
                derivedPath = derived?.path, derivedOrigin = derived?.origin, info = mapOf("radiusDp" to radiusDp)
            )
        }
    }

    /** Sunny 96x96 and 120x80 dp, squircle 48 and 56 dp: the real shape, then the canvas path in the same field. */
    private fun shapePairs() {
        listOf(
            Triple("sunny-96", 96f to 96f, true), Triple("sunny-120x80", 120f to 80f, true),
            Triple("squircle-48", 48f to 48f, false), Triple("squircle-56", 56f to 56f, false)
        ).forEach { (pair, size, sunny) ->
            val w = size.first * d
            val h = size.second * d
            val shape: Shape = if (sunny) RedesignBSunnyShape else RedesignBFolderIconShape
            val code = shapeCell("shape:$pair", pair, "code", "${pl("kod", "Code")} ${size.first.roundToInt()}×${size.second.roundToInt()} dp", w, h) { fx, fy ->
                when (val outline = shape.createOutline(Size(w, h), LayoutDirection.Ltr, Density(d))) {
                    is Outline.Generic -> outline.path
                    is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                    is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                }.also { it.translate(Offset(fx, fy)) }
            }
            val canvas = shapeCell("canvas:$pair", pair, "canvas", "${pl("płótno", "Entwurf")} ${size.first.roundToInt()}×${size.second.roundToInt()} dp", w, h) { fx, fy ->
                if (sunny) RedesignBCanvasGeometry.sunnyPath(fx + (w - min(w, h)) / 2f, fy + (h - min(w, h)) / 2f, min(w, h))
                else RedesignBCanvasGeometry.squirclePath(fx, fy, w)
            }
            place(listOf(code, canvas))
        }
    }

    private fun shapeCell(id: String, pair: String, source: String, label: String, w: Float, h: Float, path: (Float, Float) -> Path): Pending {
        val layout = measure(label, type.labelSmall, ink, inner / 2 - gap / 2 - 2 * cellPad)
        return Pending(2 * cellPad + h + gap + layout.size.height) { cell ->
            val field = Rect(cell.left + cellPad, cell.top + cellPad, cell.left + cellPad + w, cell.top + cellPad + h)
            SheetItem(
                id, SheetSection.SHAPES, cell,
                boxes = listOf(cellBox(cell), SheetBox("field", field, null, colors.getValue("outline-variant"), d)),
                paths = listOf(SheetPath("shape", path(field.left, field.top), field, colors.getValue("primary-container"), colors.getValue("primary"), 2 * d)),
                texts = listOf(text("label", layout, cell.left + cellPad, field.bottom + gap)),
                info = mapOf("pair" to pair, "source" to source)
            )
        }
    }

    private fun endMarker() {
        place(listOf(Pending(24 * d) { cell ->
            SheetItem("end", SheetSection.END, cell, boxes = listOf(SheetBox("bar", cell, colors.getValue("primary"))))
        }))
    }
}
