package com.rafaelpaula.beamdocs.core.ui.theme

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Redesign B type on the emulator (AC4, AC5). Emulator `BeamDocs_D1` (API 34) only, synthetic text only.
 *
 * - [bricolageStylesLoadTheBundledFontWithTheirOwnWeightAndOpticalSize] measures one line of the same
 *   sample at font scale 1.0, 1.5 and 2.0. Each Bricolage style of [RedesignBType] must measure the
 *   same as a control family built here straight from `R.font.bricolage_grotesque` with literal
 *   `wght` and `opsz` numbers (no `opticalSizing`), and differently from Roboto Flex, from the same
 *   style without the `opsz` axis and from the neighbouring weight (700 and 800). So a fallback
 *   family, a dropped `opsz` or swapped weights fail by style name and scale.
 * - [everyStyleRendersInPolishAndGermanAtThreeFontScales] renders all 16 styles in a 412 dp wide sheet
 *   for Polish and German at font scale 1.0, 1.5 and 2.0 (the scale is set on the composition's
 *   `Density`, so the device settings stay untouched), checks that no line overflows the sheet and
 *   writes six PNGs. The output directory is emptied at the start, so a missing file means an
 *   incomplete run.
 */
@OptIn(ExperimentalTextApi::class)
@RunWith(AndroidJUnit4::class)
class RedesignBTypeRenderInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** The Bricolage styles with the weight and optical size they must carry, written out as literals. */
    private class Expected(val name: String, val style: TextStyle, val size: Int, val weight: Int)

    private fun expected(): List<Expected> = RedesignBType.typography.let {
        listOf(
            Expected("screen-title", RedesignBType.screenTitle, 40, 800),
            Expected("display-large", it.displayLarge, 40, 800),
            Expected("display-medium", it.displayMedium, 34, 800),
            Expected("display-small", it.displaySmall, 30, 800),
            Expected("headline-large", it.headlineLarge, 26, 800),
            Expected("headline-medium", it.headlineMedium, 24, 800),
            Expected("headline-small", it.headlineSmall, 22, 700),
            Expected("title-large", it.titleLarge, 19, 700)
        )
    }

    private fun control(weight: Int, opsz: Int?): FontFamily = FontFamily(
        Font(
            resId = R.font.bricolage_grotesque,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                *listOfNotNull(FontVariation.weight(weight), opsz?.let { FontVariation.Setting("opsz", it.toFloat()) }).toTypedArray()
            )
        )
    )

    @Test
    fun bricolageStylesLoadTheBundledFontWithTheirOwnWeightAndOpticalSize() {
        val scale = mutableStateOf(1f)
        val widths = mutableMapOf<String, Float>()
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, scale.value)) {
                val measurer = rememberTextMeasurer()
                fun width(style: TextStyle): Float =
                    measurer.measure(SAMPLE, style, softWrap = false, maxLines = 1, constraints = Constraints()).getLineRight(0)
                widths.clear()
                expected().forEach { e ->
                    val sized = e.style.copy(fontFamily = null)
                    widths["${e.name}|actual"] = width(e.style)
                    widths["${e.name}|control"] = width(sized.copy(fontFamily = control(e.weight, e.size)))
                    widths["${e.name}|roboto"] = width(sized.copy(fontFamily = AppFontFamily))
                    widths["${e.name}|noOpsz"] = width(sized.copy(fontFamily = control(e.weight, null)))
                    widths["${e.name}|neighbour"] = width(sized.copy(fontFamily = control(if (e.weight == 800) 700 else 800, e.size)))
                }
            }
        }
        val problems = mutableListOf<String>()
        listOf(1f, 1.5f, 2f).forEach { value ->
            composeRule.runOnIdle { scale.value = value }
            composeRule.waitForIdle()
            expected().forEach { e ->
                val actual = widths.getValue("${e.name}|actual")
                val where = "${e.name} at font scale $value (width $actual)"
                if (abs(actual - widths.getValue("${e.name}|control")) > 0.01f) problems += "$where differs from the control built from R.font.bricolage_grotesque (wght ${e.weight}, opsz ${e.size}): ${widths["${e.name}|control"]}"
                listOf("roboto" to "Roboto Flex", "noOpsz" to "the same style without opsz", "neighbour" to "the neighbouring weight").forEach { (key, label) ->
                    if (abs(actual - widths.getValue("${e.name}|$key")) < 0.5f) problems += "$where is not distinguishable from $label (${widths["${e.name}|$key"]})"
                }
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun everyStyleRendersInPolishAndGermanAtThreeFontScales() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val output = File(context.getExternalFilesDir(null), OUTPUT_DIRECTORY)
        output.deleteRecursively()
        assertTrue("cannot create $output", output.mkdirs())
        val resolver = createFontFamilyResolver(context)
        val problems = mutableListOf<String>()
        listOf("pl" to PL, "de" to DE).forEach { (language, sample) ->
            listOf(1f, 1.5f, 2f).forEach { scale ->
                // The scale is set on the drawing Density only: the emulator's own settings stay untouched.
                val density = Density(context.resources.displayMetrics.density, scale)
                val measurer = TextMeasurer(resolver, density, LayoutDirection.Ltr)
                val sheetWidth = ceil(SHEET_WIDTH_DP * density.density).toInt()
                val padding = 12 * density.density
                val innerWidth = sheetWidth - 2 * padding.toInt()
                val gap = (8 * density.density).toInt()
                val rows = styles().map { (name, style) ->
                    val label = measurer.measure(
                        name, RedesignBType.typography.labelSmall.copy(color = Color(0xFF556080)),
                        constraints = Constraints(maxWidth = innerWidth)
                    )
                    val body = measurer.measure(
                        AnnotatedString(sample), style.copy(localeList = LocaleList(language), color = Color(0xFF0B1530)),
                        constraints = Constraints(maxWidth = innerWidth)
                    )
                    val widest = (0 until body.lineCount).maxOf { body.getLineRight(it) }
                    if (body.didOverflowWidth || body.didOverflowHeight || widest > innerWidth + 1f) {
                        problems += "$name at $language/$scale overflows: widest line $widest of $innerWidth"
                    }
                    Triple(name, label, body)
                }
                val height = 2 * padding.toInt() + rows.sumOf { (_, label, body) -> label.size.height + body.size.height + gap }
                val image = ImageBitmap(sheetWidth, height)
                CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(sheetWidth.toFloat(), height.toFloat())) {
                    drawRect(Color.White)
                    var top = padding
                    rows.forEach { (_, label, body) ->
                        drawText(label, topLeft = Offset(padding, top))
                        top += label.size.height
                        drawText(body, topLeft = Offset(padding, top))
                        top += body.size.height + gap
                    }
                }
                File(output, "redesign-b-type-$language-${(scale * 100).toInt()}.png").outputStream().use {
                    assertTrue(image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
        }
        val written = output.listFiles().orEmpty().map { it.name }.sorted()
        assertEquals("six PNGs expected in $output", 6, written.size)
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private fun styles(): List<Pair<String, TextStyle>> = RedesignBType.typography.let {
        listOf(
            "screen-title" to RedesignBType.screenTitle,
            "display-large" to it.displayLarge, "display-medium" to it.displayMedium, "display-small" to it.displaySmall,
            "headline-large" to it.headlineLarge, "headline-medium" to it.headlineMedium, "headline-small" to it.headlineSmall,
            "title-large" to it.titleLarge, "title-medium" to it.titleMedium, "title-small" to it.titleSmall,
            "body-large" to it.bodyLarge, "body-medium" to it.bodyMedium, "body-small" to it.bodySmall,
            "label-large" to it.labelLarge, "label-medium" to it.labelMedium, "label-small" to it.labelSmall
        )
    }

    private companion object {
        const val OUTPUT_DIRECTORY = "redesign-b-type"
        const val SHEET_WIDTH_DP = 412
        const val SAMPLE = "Dokumenty i umowy Wg 0123 Qjy"
        const val PL = "Zażółć gęślą jaźń: Dokumenty, umowy i gwarancje 0123456789"
        const val DE = "Größenänderung ÄÖÜ äöüß: Rechtsschutzversicherungsunterlagen 0123456789"
    }
}
