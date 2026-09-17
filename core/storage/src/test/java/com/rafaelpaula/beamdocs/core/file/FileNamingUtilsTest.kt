package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class FileNamingUtilsTest {

    @Test
    fun `generateFileName returns correct prefix for FREE tier`() {
        val calendar = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 18, 7, 18, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val fileName = FileNamingUtils.generateFileName(isPro = false, date = calendar.time)
        assertEquals("Scan 2026-05-18 07-18.pdf", fileName)
    }

    @Test
    fun `generateFileName returns correct prefix for PRO tier`() {
        val calendar = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 18, 7, 18, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val fileName = FileNamingUtils.generateFileName(isPro = true, date = calendar.time)
        assertEquals("Scan 2026-05-18 07-18.pdf", fileName)
    }

    @Test
    fun `getUniqueName returns original name if it does not exist`() {
        val name = "test.pdf"
        val result = FileNamingUtils.getUniqueName(name) { false }
        assertEquals("test.pdf", result)
    }

    @Test
    fun `getUniqueName appends suffix if name exists once`() {
        val name = "test.pdf"
        val existingNames = setOf("test.pdf")
        val result = FileNamingUtils.getUniqueName(name) { it in existingNames }
        assertEquals("test (1).pdf", result)
    }

    @Test
    fun `getUniqueName increments suffix if multiple exist`() {
        val name = "test.pdf"
        val existingNames = setOf("test.pdf", "test (1).pdf", "test (2).pdf")
        val result = FileNamingUtils.getUniqueName(name) { it in existingNames }
        assertEquals("test (3).pdf", result)
    }

    @Test
    fun `getUniqueName works without extension`() {
        val name = "README"
        val existingNames = setOf("README")
        val result = FileNamingUtils.getUniqueName(name) { it in existingNames }
        assertEquals("README (1)", result)
    }

    @Test
    fun `sanitizePdfFileName removes path separators`() {
        val result = FileNamingUtils.sanitizePdfFileName("../folder\\invoice.pdf")
        assertEquals("folder invoice.pdf", result)
    }

    @Test
    fun `sanitizePdfFileName removes control characters and dot traversal`() {
        val result = FileNamingUtils.sanitizePdfFileName("..\u0000..\nsecret.pdf")
        assertEquals("secret.pdf", result)
    }

    @Test
    fun `sanitizePdfFileName falls back when name is blank after sanitizing`() {
        val result = FileNamingUtils.sanitizePdfFileName("../..")
        assertEquals("Scan.pdf", result)
    }

    @Test
    fun `sanitizePdfFileName limits very long names`() {
        val result = FileNamingUtils.sanitizePdfFileName("a".repeat(200) + ".pdf")
        assertEquals(120, result.length)
        assertEquals(".pdf", result.takeLast(4))
    }

    @Test
    fun `removeStoredPdfExtension drops only one trailing pdf or bdpdf extension in any case`() {
        assertEquals("Umowa_firma", FileNamingUtils.removeStoredPdfExtension("Umowa_firma.pdf"))
        assertEquals("Umowa  firma", FileNamingUtils.removeStoredPdfExtension("Umowa  firma.PDF"))
        assertEquals("Rachunek", FileNamingUtils.removeStoredPdfExtension("Rachunek.BdPdf"))
        assertEquals("Plan.pdf", FileNamingUtils.removeStoredPdfExtension("Plan.pdf.pdf"))
        assertEquals("Notatka.pdf.txt", FileNamingUtils.removeStoredPdfExtension("Notatka.pdf.txt"))
        assertEquals("Umowa", FileNamingUtils.removeStoredPdfExtension("Umowa"))
    }
}
