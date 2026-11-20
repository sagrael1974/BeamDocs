package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.signatures.domain.model.DateStampFormat
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.Dispatchers

private val testDispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default)

/**
 * The text stamp bitmap on a real device font (Fill and Sign Lite, Slice 2): diacritics, umlauts
 * and descenders are never clipped, every line shares one height, the aspect a stamp is sized by is
 * the aspect it renders at, and a glyph the font lacks renders instead of crashing.
 */
@RunWith(AndroidJUnit4::class)
class TextStampRendererTest {

    private val renderer = TextStampRenderer(testDispatchers)

    @Test
    fun diacritics_umlauts_and_descenders_are_never_clipped() {
        // Stacked capital accents ("Ể", "Ǻ") reach above the font's ascent, so they prove the box
        // follows the glyphs and not the ascent alone.
        listOf("Zażółć gęślą jaźń", "Größe", "Ação", "ÉÀÇ gjpqy", "Ể Ǻ Ẫ", TextStampSpec.CHECK_MARK).forEach { text ->
            withRendered(text) { bitmap -> assertInkedAndUnclipped(text, bitmap) }
        }
    }

    @Test
    fun every_line_renders_at_the_same_height() {
        val heights = listOf("a", "Zażółć gęślą jaźń", "Größe", "Ação", TextStampSpec.CHECK_MARK)
            .map { renderer.layout(it).heightPx }
            .toSet()

        assertEquals("one render height for every line, got $heights", 1, heights.size)
    }

    @Test
    fun a_full_length_line_renders_whole_at_its_measured_aspect() {
        val text = "Zażółć gęślą jaźń, Größe, Ação - ".repeat(3).take(TextStampSpec.MAX_CODE_POINTS)
        assertEquals(TextStampSpec.MAX_CODE_POINTS, text.codePointCount(0, text.length))

        val layout = renderer.layout(text)
        withRendered(text) { bitmap ->
            assertEquals(layout.widthPx, bitmap.width)
            assertEquals(layout.heightPx, bitmap.height)
            assertInkedAndUnclipped("80 code points", bitmap)
        }
        assertEquals("the same text keeps the same aspect", layout, renderer.layout(text))
        assertTrue("a long line is much wider than tall, got ${layout.aspectRatio}", layout.aspectRatio > 20f)
    }

    @Test
    fun a_glyph_the_font_lacks_renders_without_crashing() {
        // A private-use code point and an unassigned one: the platform draws its fallback glyph.
        listOf("AB", "A͸B").forEach { text ->
            withRendered(text) { bitmap -> assertInkedAndUnclipped(text, bitmap) }
        }
    }

    @Test
    fun every_app_language_dates_with_a_four_digit_year_on_device() {
        // The device's ICU patterns, not the JVM's CLDR copy the domain tests run on.
        val date = LocalDate.of(2026, 3, 7)
        val twoDigitYear = Regex("""(^|\D)26(\D|$)""")
        listOf("en", "pl", "de", "es", "fr", "it", "nl", "pt").forEach { language ->
            val text = DateStampFormat.format(date, Locale.forLanguageTag(language))
            assertTrue("$language: $text", text.contains("2026") && text.contains("7") && text.contains("3"))
            assertFalse("$language: two-digit year in $text", twoDigitYear.containsMatchIn(text))
        }
    }

    private fun assertInkedAndUnclipped(label: String, bitmap: Bitmap) {
        val pixels = IntArray(bitmap.width * bitmap.height)
            .also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
        fun alphaAt(x: Int, y: Int) = Color.alpha(pixels[y * bitmap.width + x])

        assertTrue("$label: no ink", pixels.any { Color.alpha(it) > 0 })
        for (x in 0 until bitmap.width) {
            assertEquals("$label: ink on the top row at x=$x", 0, alphaAt(x, 0))
            assertEquals("$label: ink on the bottom row at x=$x", 0, alphaAt(x, bitmap.height - 1))
        }
        for (y in 0 until bitmap.height) {
            assertEquals("$label: ink on the left column at y=$y", 0, alphaAt(0, y))
            assertEquals("$label: ink on the right column at y=$y", 0, alphaAt(bitmap.width - 1, y))
        }
    }

    private inline fun withRendered(text: String, block: (Bitmap) -> Unit) {
        val bitmap = renderer.render(text)
        try {
            block(bitmap)
        } finally {
            bitmap.recycle()
        }
    }
}
