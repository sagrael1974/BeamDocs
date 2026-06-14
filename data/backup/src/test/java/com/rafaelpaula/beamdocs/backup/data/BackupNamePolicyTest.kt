package com.rafaelpaula.beamdocs.backup.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BackupNamePolicyTest {
    @Test
    fun folderName_usesUnfiledForBlankNames() {
        assertEquals("_Unfiled", BackupNamePolicy.folderName(null))
        assertEquals("_Unfiled", BackupNamePolicy.folderName("   "))
    }

    @Test
    fun pdfDisplayName_removesUnsafeSeparatorsAndPdfExtension() {
        val name = BackupNamePolicy.pdfDisplayName(
            documentId = 42,
            originalFileName = """Invoice:ACME/2026?.pdf""",
            nowMillis = 1234L
        )

        assertEquals("Invoice_ACME_2026__1234_42", name)
        assertFalse(name.endsWith(".pdf"))
    }

    @Test
    fun monthFolder_usesYearMonthFormatForAutoBackups() {
        assertEquals("1970-01", BackupNamePolicy.monthFolder(0L))
    }
}
