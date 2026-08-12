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
    fun bdbakDisplayName_usesADateTheUserCanReadMonthsLater() {
        assertEquals("BeamDocs-1970-01-01.bdbak", BackupNamePolicy.bdbakDisplayName(nowMillis = dayMillis()))
    }

    @Test
    fun bdbakDisplayName_suffixesInsteadOfColliding() {
        val day = dayMillis()
        val first = BackupNamePolicy.bdbakDisplayName(day)
        val second = BackupNamePolicy.bdbakDisplayName(day, listOf(first))
        // Case-insensitively, because SAF folders on removable media are.
        val third = BackupNamePolicy.bdbakDisplayName(day, listOf(first.uppercase(), second.uppercase()))

        assertEquals("BeamDocs-1970-01-01 (2).bdbak", second)
        assertEquals("BeamDocs-1970-01-01 (3).bdbak", third)
    }

    private fun dayMillis(): Long =
        java.util.GregorianCalendar(1970, java.util.Calendar.JANUARY, 1, 12, 0).timeInMillis

    @Test
    fun monthFolder_usesYearMonthFormatForAutoBackups() {
        assertEquals("1970-01", BackupNamePolicy.monthFolder(0L))
    }
}
