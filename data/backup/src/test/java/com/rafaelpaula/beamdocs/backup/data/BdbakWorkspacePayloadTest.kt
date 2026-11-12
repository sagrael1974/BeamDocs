package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.BDBAK_V4_SOURCE_TYPES
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BdbakWorkspacePayloadTest {

    @Test
    fun encode_roundTripsFoldersDocumentsAndReminders() {
        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = snapshot(),
            folderRefById = folderRefs(),
            documentRefById = documentRefs()
        )

        assertEquals(payload, BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload)))
    }

    @Test
    fun build_resolvesFoldersFavoritesAndRemindersThroughArchiveRefs() {
        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = snapshot(),
            folderRefById = folderRefs(),
            documentRefById = documentRefs()
        )

        assertEquals(
            listOf("folder_0" to "Faktury", "folder_1" to "Umowy"),
            payload.folders.map { it.ref to it.name }
        )
        assertEquals(listOf(true, false), payload.folders.map { it.isPinned })
        assertEquals(
            listOf(
                Triple("document_7_pdf", "Faktura marzec.pdf", "folder_0"),
                Triple("document_8_pdf", "Umowa najmu.pdf", null)
            ),
            payload.documents.map { Triple(it.ref, it.title, it.folderRef) }
        )
        assertEquals(listOf(true, false), payload.documents.map { it.isFavorite })
        assertEquals(
            listOf("document_7_pdf" to "Zapłać fakturę"),
            payload.reminders.map { it.documentRef to it.title }
        )
        assertEquals(DocumentReminderOption.THREE_DAYS.name, payload.reminders.single().reminderOption)
    }

    @Test
    fun build_dropsDocumentsAndRemindersThePrePassSkipped() {
        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = snapshot(),
            folderRefById = folderRefs(),
            // Document 7 vanished between the snapshot and the streaming pre-pass.
            documentRefById = mapOf(8L to "document_8_pdf")
        )

        assertEquals(listOf("document_8_pdf"), payload.documents.map { it.ref })
        assertEquals(emptyList<BdbakWorkspaceReminder>(), payload.reminders)
        // Folders are library organization and survive a skipped document.
        assertEquals(2, payload.folders.size)
    }

    @Test
    fun folderRefs_areArchiveLocalAndDoNotLeakSourceIds() {
        val refs = BdbakWorkspacePayloadBuilder.folderRefsById(snapshot().folders)

        assertEquals(mapOf(41L to "folder_0", 42L to "folder_1"), refs)
    }

    @Test
    fun decode_rejectsAnUnknownPayloadVersion() {
        val encoded = BdbakWorkspacePayloadCodec
            .encode(BdbakWorkspacePayload(version = 3))
            .decodeToString()
            .replace("\"version\":3", "\"version\":4")

        assertNull(BdbakWorkspacePayloadCodec.decode(encoded.toByteArray()))
    }

    @Test
    fun anEditedDocumentKeepsItsArchivedBindingAndAV1PayloadStillReads() {
        val revision = BdbakWorkspaceRevision(2, "dpdf:source", "dtxt:elements", "dthm:signature")
        val payload = BdbakWorkspacePayload(
            documents = listOf(
                BdbakWorkspaceDocument("dpdf:current", "Filled.pdf", 1L, 1, 3L, null, false, revision, SCANNED_ORIGIN),
                BdbakWorkspaceDocument("dpdf:plain", "Plain.pdf", 1L, 1, 3L, null, false, origin = SCANNED_ORIGIN)
            )
        )
        assertEquals(payload, BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload)))
        val unsigned = payload.copy(documents = listOf(payload.documents[0].copy(revision = revision.copy(signatureRef = null))))
        assertEquals(unsigned, BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(unsigned)))

        val v1 = BdbakWorkspacePayloadCodec.encode(payload.copy(version = 1, documents = payload.documents.drop(1)))
        assertEquals(1, BdbakWorkspacePayloadCodec.decode(v1)?.version)
        // Before payload v3 a reader ignores group A even when a record happens to carry it.
        assertNull(BdbakWorkspacePayloadCodec.decode(v1)?.documents?.single()?.origin)
    }

    @Test
    fun aMalformedRevisionFailsThePayloadInsteadOfFlatteningTheDocument() {
        val document = BdbakWorkspaceDocument(
            "dpdf:current", "Filled.pdf", 1L, 1, 3L, null, false,
            BdbakWorkspaceRevision(2, "dpdf:source", "dtxt:elements", null),
            SCANNED_ORIGIN
        )
        val encoded = BdbakWorkspacePayloadCodec.encode(BdbakWorkspacePayload(documents = listOf(document))).decodeToString()
        assertEquals(document, BdbakWorkspacePayloadCodec.decode(encoded.toByteArray())?.documents?.single())
        listOf(
            encoded.replace("\"revision\":2", "\"revision\":0"),
            encoded.replace("\"sourceRef\":\"dpdf:source\"", "\"sourceRef\":\"\""),
            encoded.replace("\"elementsRef\":\"dtxt:elements\",", ""),
            encoded.replace("\"signatureRef\":null", "\"signatureRef\":\"\"")
        ).forEach { malformed ->
            assertTrue(malformed != encoded)
            assertNull(malformed, BdbakWorkspacePayloadCodec.decode(malformed.toByteArray()))
        }
    }

    /**
     * BK2a: payload v3 ignores fields a later slice adds inside it (BK2b/BK2c extend v3 within
     * format v4) but refuses a record it cannot read, where payload v2 drops that record as before.
     */
    @Test
    fun payloadV3IgnoresLaterFieldsAndRefusesAnUnreadableRecord() {
        val payload = BdbakWorkspacePayload(
            documents = listOf(BdbakWorkspaceDocument("dpdf:a", "A.pdf", 1L, 1, 3L, null, false, origin = SCANNED_ORIGIN))
        )
        val encoded = BdbakWorkspacePayloadCodec.encode(payload).decodeToString()
        val extended = encoded
            .replace("\"documents\":[", "\"learning\":{\"rules\":[]},\"documents\":[")
            .replace("\"sourceType\":\"scan\"", "\"sourceType\":\"scan\",\"laterField\":true")
        assertTrue(extended.contains("laterField") && extended.contains("learning"))
        assertEquals(payload, BdbakWorkspacePayloadCodec.decode(extended.toByteArray()))

        val badReminder = encoded.replace("\"reminders\":[]", "\"reminders\":[{\"title\":\"x\"}]")
        assertTrue(badReminder != encoded)
        assertNull(BdbakWorkspacePayloadCodec.decode(badReminder.toByteArray()))
        val v2 = BdbakWorkspacePayloadCodec.decode(badReminder.replace("\"version\":3", "\"version\":2").toByteArray())
        assertEquals(emptyList<BdbakWorkspaceReminder>(), v2?.reminders)
        assertNull("payload v2 carries no group A", v2?.documents?.single()?.origin)
    }

    /** BK2a writer: group A travels for every document, a type only when the user chose it. */
    @Test
    fun build_carriesGroupAAndAManualTypeOnlyForAUserType() {
        val manual = document(id = 7L, name = "Faktura marzec.pdf", folderId = null, isFavorite = false).copy(
            nameSource = DocumentNameSource.GENERATED,
            requiresSignature = true,
            sourceType = SOURCE_TYPE_IMPORT,
            analysisType = "INVOICE",
            category = "invoice",
            typeSource = DocumentTypeSource.USER
        )
        val analysed = document(id = 8L, name = "Umowa najmu.pdf", folderId = null, isFavorite = false).copy(
            analysisType = "CONTRACT",
            category = "contract",
            typeSource = DocumentTypeSource.AUTO
        )

        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = BackupWorkspaceSnapshot(documents = listOf(manual, analysed), folders = emptyList(), reminders = emptyList()),
            folderRefById = emptyMap(),
            documentRefById = documentRefs()
        )

        assertEquals(
            BdbakDocumentOrigin(DocumentNameSource.GENERATED, true, SOURCE_TYPE_IMPORT, BdbakManualType("INVOICE", "invoice")),
            payload.documents[0].origin
        )
        assertEquals(BdbakDocumentOrigin(DocumentNameSource.USER, false, SOURCE_TYPE_SCAN, null), payload.documents[1].origin)
        assertEquals(payload, BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload)))
    }

    /**
     * BK3: the v4 `sourceType` set is exactly what the app has ever written. Changing it is a format
     * change (Development Rules -> Backup And Restore), so this literal set is the alarm.
     */
    @Test
    fun theV4SourceTypeSetIsExactlyScanImportRestore() {
        assertEquals(setOf("scan", "import", "restore"), BDBAK_V4_SOURCE_TYPES)
    }

    /** BK3 writer: an unknown value leaves as `restore` and only in the archive; the row keeps it. */
    @Test
    fun build_writesAnUnknownSourceTypeAsRestoreAndLeavesTheRowAlone() {
        val camera = document(id = 7L, name = "Synthetic.pdf", folderId = null, isFavorite = false).copy(sourceType = "camera")

        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = BackupWorkspaceSnapshot(documents = listOf(camera), folders = emptyList(), reminders = emptyList()),
            folderRefById = emptyMap(),
            documentRefById = documentRefs()
        )

        assertEquals(SOURCE_TYPE_RESTORE, payload.documents.single().origin?.sourceType)
        assertEquals("camera", camera.sourceType)
        assertEquals(payload, BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload)))
    }

    @Test
    fun decode_returnsNullForGarbageInsteadOfThrowing() {
        assertNull(BdbakWorkspacePayloadCodec.decode("not json".toByteArray()))
        assertNull(BdbakWorkspacePayloadCodec.decode(ByteArray(0)))
    }

    @Test
    fun manifestCarriesNoTitlesFolderNamesOrReminderText() {
        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = snapshot(),
            folderRefById = folderRefs(),
            documentRefById = documentRefs()
        )
        val manifest = BdbakManifest(
            appVersion = "1.0.0",
            createdAt = 1000L,
            entries = listOf(
                BdbakManifestEntry(
                    ref = BDBAK_WORKSPACE_ENTRY_REF,
                    kind = BDBAK_WORKSPACE_ENTRY_KIND,
                    byteSize = BdbakWorkspacePayloadCodec.encode(payload).size.toLong(),
                    createdAt = 1000L
                ),
                BdbakManifestEntry(
                    ref = "document_7_pdf",
                    kind = "document_pdf",
                    byteSize = 12L,
                    createdAt = 1000L,
                    folderRef = "folder_0"
                )
            )
        )

        val head = BdbakArchiveCodec.encodeHead(headerFixture(), manifest) as BdbakEncodeHeadResult.Success
        val manifestText = head.head.manifestBytes.decodeToString()

        listOf("Faktura marzec", "Umowa najmu", "Faktury", "Umowy", "Zapłać fakturę").forEach { secret ->
            assertFalse("manifest leaks '$secret'", manifestText.contains(secret))
        }
        assertTrue(manifestText.contains("folder_0"))
    }

    @Test
    fun build_omitsTheReminderTimeWhenItIsTheDefault() {
        listOf(null, "09:00", "not-a-time").forEach { storedTime ->
            val payload = BdbakWorkspacePayloadBuilder.build(
                snapshot = snapshot(reminderTime = storedTime),
                folderRefById = folderRefs(),
                documentRefById = documentRefs()
            )

            assertNull("stored time $storedTime", payload.reminders.single().reminderTime)
        }
    }

    @Test
    fun build_keepsAReminderTimeThatDiffersFromTheDefault() {
        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = snapshot(reminderTime = "18:45"),
            folderRefById = folderRefs(),
            documentRefById = documentRefs()
        )

        assertEquals("18:45", payload.reminders.single().reminderTime)
        assertEquals(payload, BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload)))
    }

    @Test
    fun decode_readsAnArchiveWrittenWithoutTheReminderTimeField() {
        val withoutField = BdbakWorkspacePayloadCodec
            .encode(
                BdbakWorkspacePayloadBuilder.build(
                    snapshot = snapshot(reminderTime = "18:45"),
                    folderRefById = folderRefs(),
                    documentRefById = documentRefs()
                )
            )
            .decodeToString()
            .replace("\"reminderTime\":\"18:45\",", "")

        val decoded = BdbakWorkspacePayloadCodec.decode(withoutField.toByteArray())

        assertNull(decoded?.reminders?.single()?.reminderTime)
    }

    @Test
    fun decode_treatsAnUnusableReminderTimeAsTheDefault() {
        val corrupted = BdbakWorkspacePayloadCodec
            .encode(
                BdbakWorkspacePayloadBuilder.build(
                    snapshot = snapshot(reminderTime = "18:45"),
                    folderRefById = folderRefs(),
                    documentRefById = documentRefs()
                )
            )
            .decodeToString()
            .replace("18:45", "25:99")

        val decoded = BdbakWorkspacePayloadCodec.decode(corrupted.toByteArray())

        assertNull(decoded?.reminders?.single()?.reminderTime)
    }

    private fun snapshot(reminderTime: String? = null): BackupWorkspaceSnapshot =
        BackupWorkspaceSnapshot(
            documents = listOf(
                document(id = 7L, name = "Faktura marzec.pdf", folderId = 41L, isFavorite = true),
                document(id = 8L, name = "Umowa najmu.pdf", folderId = null, isFavorite = false)
            ),
            folders = listOf(
                FolderItem(id = 41L, name = "Faktury", createdAt = 900L, isPinned = true),
                FolderItem(id = 42L, name = "Umowy", createdAt = 950L, isPinned = false)
            ),
            reminders = listOf(
                DocumentReminder(
                    reminderId = "reminder-1",
                    documentId = 7L,
                    title = "Zapłać fakturę",
                    dueDate = "2026-09-01",
                    reminderTime = reminderTime,
                    reminderOption = DocumentReminderOption.THREE_DAYS,
                    source = DocumentReminderSource.MANUAL,
                    createdAt = 1000L,
                    updatedAt = 1000L
                )
            )
        )

    private fun folderRefs(): Map<Long, String> = mapOf(41L to "folder_0", 42L to "folder_1")

    private fun documentRefs(): Map<Long, String> =
        mapOf(7L to "document_7_pdf", 8L to "document_8_pdf")

    private fun document(
        id: Long,
        name: String,
        folderId: Long?,
        isFavorite: Boolean
    ): DocumentItem =
        DocumentItem(
            id = id,
            fileName = name,
            fileUri = "secure/$id.bdpdf",
            thumbnailUri = null,
            createdAt = 1000L + id,
            pageCount = 3,
            fileSizeBytes = 4096L,
            folderId = folderId,
            isFavorite = isFavorite
        )

    private fun headerFixture(): BdbakHeader =
        BdbakHeader(
            kdfAlgorithm = BdbakEncryptedBackupCreator.KDF_ALGORITHM,
            kdfParams = BdbakKdfParams(
                version = 1,
                iterations = BdbakFormatLimits.MIN_KDF_ITERATIONS,
                saltBytes = BdbakFormatLimits.MIN_SALT_BYTES
            ),
            saltBase64 = java.util.Base64.getEncoder().encodeToString(ByteArray(16)),
            archiveNonceBase64 = java.util.Base64.getEncoder().encodeToString(ByteArray(12))
        )
}
