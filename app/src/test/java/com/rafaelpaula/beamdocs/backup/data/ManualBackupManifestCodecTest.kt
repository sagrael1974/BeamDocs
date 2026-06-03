package com.rafaelpaula.beamdocs.backup.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ManualBackupManifestCodecTest {
    @Test
    fun parse_readsManualRestoreEntries() {
        val manifest = """
            {
              "schemaVersion": 1,
              "appVersion": "1.0.0",
              "backupSessionId": "20260603_120000_000",
              "backupType": "manual",
              "createdAt": 1000,
              "documents": [
                {
                  "documentId": 7,
                  "folderId": 3,
                  "folderName": "Bills",
                  "relativePath": "Bills/Invoice.pdf",
                  "backupFileName": "Invoice.pdf",
                  "mimeType": "application/pdf",
                  "byteSize": 123,
                  "createdAt": 900,
                  "backedUpAt": 1100
                }
              ]
            }
        """.trimIndent()

        val parsed = ManualBackupManifestCodec.parse(manifest)

        assertNotNull(parsed)
        assertEquals("20260603_120000_000", parsed!!.sessionId)
        assertEquals(1000L, parsed.createdAt)
        assertEquals(1, parsed.documents.size)
        assertEquals("Bills/Invoice.pdf", parsed.documents.single().relativePath)
    }

    @Test
    fun parse_rejectsAutoManifest() {
        val parsed = ManualBackupManifestCodec.parse(
            """
                {
                  "schemaVersion": 1,
                  "backupType": "auto",
                  "backupSessionId": "20260603_120000_000",
                  "appVersion": "1.0.0",
                  "createdAt": 1000,
                  "documents": []
                }
            """.trimIndent()
        )

        assertNull(parsed)
    }
}
