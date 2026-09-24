package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfExportFileNamePolicyTest {

    @Test
    fun `the list title becomes the file name with one pdf extension`() {
        assertEquals("qa-a.pdf", PdfExportFileNamePolicy.fileName("qa-a"))
        assertEquals("qa-a.pdf", PdfExportFileNamePolicy.fileName("  qa-a  "))
    }

    @Test
    fun `Polish German emoji and title separators survive`() {
        listOf(
            "Umowa najmu – Łódź, żółć",
            "Stromrechnung Müller Straße",
            "Allegro · Faktura",
            "Paragon 🧾 Biedronka",
            "Rodzina 👨‍👩‍👧 zdjęcia"
        ).forEach { title ->
            assertEquals("$title.pdf", PdfExportFileNamePolicy.fileName(title))
        }
    }

    @Test
    fun `path separators and control characters are sanitized`() {
        assertEquals("a b c.pdf", PdfExportFileNamePolicy.fileName("a/b\\c"))
        assertEquals("a b.pdf", PdfExportFileNamePolicy.fileName("a\n\tb"))
    }

    @Test
    fun `repeated stored extensions collapse to one pdf extension in any case`() {
        mapOf(
            "Rechnung.pdf" to "Rechnung.pdf",
            "Rechnung.PDF.pdf" to "Rechnung.pdf",
            "scan.bdpdf" to "scan.pdf",
            "scan.pdf.BDPDF.Pdf" to "scan.pdf",
            "scan .pdf .pdf" to "scan.pdf",
            "scan.pdf/" to "scan.pdf",
            "scan.pdf\u0000" to "scan.pdf"
        ).forEach { (title, expected) ->
            assertEquals(title, expected, PdfExportFileNamePolicy.fileName(title))
        }
    }

    @Test
    fun `a pdf-like word inside the title is kept`() {
        assertEquals("pdf export.pdf", PdfExportFileNamePolicy.fileName("pdf export"))
        assertEquals("notes.pdfx.pdf", PdfExportFileNamePolicy.fileName("notes.pdfx"))
    }

    @Test
    fun `an empty title falls back to Scan`() {
        listOf("", "   ", ".pdf", ".PDF.bdpdf", "...", "/", "\n").forEach { title ->
            assertEquals("Scan.pdf", PdfExportFileNamePolicy.fileName(title))
        }
    }

    @Test
    fun `a long title is capped at 120 UTF-16 units including the extension`() {
        val name = PdfExportFileNamePolicy.fileName("a".repeat(300))

        assertEquals(120, name.length)
        assertTrue(name.endsWith(".pdf"))
    }

    @Test
    fun `the cap never splits a surrogate pair`() {
        // 115 letters leave room for one UTF-16 unit before the 116-unit base cap: half an emoji.
        val name = PdfExportFileNamePolicy.fileName("a".repeat(115) + "🧾".repeat(5))

        assertEquals("a".repeat(115) + ".pdf", name)
        assertAllSurrogatesPaired(name)
    }

    @Test
    fun `an emoji that fits the cap whole is kept`() {
        val name = PdfExportFileNamePolicy.fileName("a".repeat(114) + "🧾".repeat(5))

        assertEquals("a".repeat(114) + "🧾" + ".pdf", name)
        assertAllSurrogatesPaired(name)
    }

    @Test
    fun `signed copies and equal titles get no suffix`() {
        assertEquals("qa-a.pdf", PdfExportFileNamePolicy.fileName("qa-a"))
        assertEquals(PdfExportFileNamePolicy.fileName("qa-a"), PdfExportFileNamePolicy.fileName("qa-a.pdf"))
        assertFalse(PdfExportFileNamePolicy.fileName("qa-a").contains("("))
    }

    private fun assertAllSurrogatesPaired(name: String) {
        var index = 0
        while (index < name.length) {
            val char = name[index]
            if (char.isHighSurrogate()) {
                assertTrue(index + 1 < name.length && name[index + 1].isLowSurrogate())
                index += 2
            } else {
                assertFalse(char.isLowSurrogate())
                index++
            }
        }
    }
}
