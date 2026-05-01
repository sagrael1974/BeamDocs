package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class FileNamingUtilsTest {

    @Test
    fun `generateFileName returns correct prefix for FREE tier`() {
        val calendar = Calendar.getInstance()
        val fileName = FileNamingUtils.generateFileName(isPro = false, date = calendar.time)
        assert(fileName.startsWith("Scan_"))
        assert(fileName.endsWith(".pdf"))
    }

    @Test
    fun `generateFileName returns correct prefix for PRO tier`() {
        val calendar = Calendar.getInstance()
        val fileName = FileNamingUtils.generateFileName(isPro = true, date = calendar.time)
        assert(fileName.startsWith("Document_"))
        assert(fileName.endsWith(".pdf"))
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
}
