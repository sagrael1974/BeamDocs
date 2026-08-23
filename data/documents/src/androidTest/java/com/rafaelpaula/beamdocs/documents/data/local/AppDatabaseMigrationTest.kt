package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate15To16AddsIsPinnedWithDefaultZero() {
        helper.createDatabase(TEST_DB, 15).apply {
            createVersion15Schema()
            execSQL("INSERT INTO folders (id, name, createdAt) VALUES (1, 'Contracts', 100)")
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            16,
            true,
            AppDatabase.MIGRATION_15_16
        )

        db.query("PRAGMA table_info(`folders`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            var hasIsPinned = false
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == "isPinned") {
                    hasIsPinned = true
                }
            }
            assertTrue(hasIsPinned)
        }

        db.query("SELECT isPinned FROM folders WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun migrate16To17AddsSafeNamingDecisionAggregates() {
        helper.createDatabase(TEST_DB, 16).apply {
            createVersion15Schema()
            execSQL("ALTER TABLE folders ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
            execSQL("""
                INSERT INTO documents (
                    id,
                    fileName,
                    fileUri,
                    createdAt,
                    pageCount,
                    ocrStatus,
                    requiresSignature,
                    sourceType,
                    isPending
                ) VALUES (
                    1,
                    'scan.pdf',
                    'secure-ref',
                    100,
                    1,
                    'DONE',
                    0,
                    'scan',
                    0
                )
            """.trimIndent())
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            17,
            true,
            AppDatabase.MIGRATION_16_17
        )

        db.query("PRAGMA table_info(`documents`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val columns = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                columns += cursor.getString(nameIndex)
            }
            assertTrue(columns.contains("namingFinalPrivacyBand"))
            assertTrue(columns.contains("namingSuppressedFieldCount"))
        }

        db.query("""
            SELECT namingFinalPrivacyBand, namingSuppressedFieldCount
            FROM documents
            WHERE id = 1
        """.trimIndent()).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertTrue(cursor.isNull(0))
            assertEquals(0, cursor.getInt(1))
        }
    }

    @Test
    fun migrate17To18CreatesPendingScanSessions() {
        helper.createDatabase(TEST_DB, 17).apply {
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            18,
            true,
            AppDatabase.MIGRATION_17_18
        )

        db.query("PRAGMA table_info(`pending_scan_sessions`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val columns = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                columns += cursor.getString(nameIndex)
            }
            assertTrue(columns.containsAll(PENDING_SCAN_SESSION_COLUMNS))
        }

        db.query("PRAGMA index_list(`pending_scan_sessions`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val indexes = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                indexes += cursor.getString(nameIndex)
            }
            assertTrue(indexes.contains("index_pending_scan_sessions_status"))
            assertTrue(indexes.contains("index_pending_scan_sessions_documentId"))
            assertTrue(indexes.contains("index_pending_scan_sessions_activeLeaseUntil"))
        }

        db.execSQL("""
            INSERT INTO pending_scan_sessions (
                sessionId,
                sourceType,
                stagedPdfRef,
                displayName,
                pageCount,
                requiresSignature,
                status,
                documentId,
                thumbnailRef,
                errorCode,
                createdAt,
                updatedAt,
                lastOpenedAt,
                activeLeaseUntil
            ) VALUES (
                'session-1',
                'SCAN',
                'staged/session-1.pdf',
                'Scan 2026.pdf',
                2,
                1,
                'READY_FOR_REVIEW',
                NULL,
                NULL,
                NULL,
                100,
                110,
                120,
                180
            )
        """.trimIndent())

        db.query("""
            SELECT sourceType, status, pageCount, requiresSignature, activeLeaseUntil
            FROM pending_scan_sessions
            WHERE sessionId = 'session-1'
        """.trimIndent()).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("SCAN", cursor.getString(0))
            assertEquals("READY_FOR_REVIEW", cursor.getString(1))
            assertEquals(2, cursor.getInt(2))
            assertEquals(1, cursor.getInt(3))
            assertEquals(180L, cursor.getLong(4))
        }
    }

    @Test
    fun migrate18To19AddsPendingSessionIdToDocuments() {
        helper.createDatabase(TEST_DB, 18).apply {
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            19,
            true,
            AppDatabase.MIGRATION_18_19
        )

        db.query("PRAGMA table_info(`documents`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val columns = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                columns += cursor.getString(nameIndex)
            }
            assertTrue(columns.contains("pendingSessionId"))
        }

        db.query("PRAGMA index_list(`documents`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val indexes = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                indexes += cursor.getString(nameIndex)
            }
            assertTrue(indexes.contains("index_documents_pendingSessionId"))
        }
    }

    @Test
    fun migrate19To20AddsIsFavoriteWithDefaultZero() {
        helper.createDatabase(TEST_DB, 15).apply {
            createVersion15Schema()
            execSQL("""
                INSERT INTO documents (
                    id,
                    fileName,
                    fileUri,
                    createdAt,
                    pageCount,
                    ocrStatus,
                    requiresSignature,
                    sourceType,
                    isPending
                ) VALUES (
                    1,
                    'scan.pdf',
                    'secure-ref',
                    100,
                    1,
                    'NONE',
                    0,
                    'scan',
                    0
                )
            """.trimIndent())
            close()
        }

        helper.runMigrationsAndValidate(
            TEST_DB,
            19,
            true,
            AppDatabase.MIGRATION_15_16,
            AppDatabase.MIGRATION_16_17,
            AppDatabase.MIGRATION_17_18,
            AppDatabase.MIGRATION_18_19
        ).close()

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            20,
            true,
            AppDatabase.MIGRATION_19_20
        )

        db.query("PRAGMA table_info(`documents`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val columns = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                columns += cursor.getString(nameIndex)
            }
            assertTrue(columns.contains("isFavorite"))
        }

        db.query("SELECT isFavorite FROM documents WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun migrate20To21AddsNameSourceWithDefaultUserForExistingDocuments() {
        helper.createDatabase(TEST_DB, 15).apply {
            createVersion15Schema()
            execSQL("""
                INSERT INTO documents (
                    id,
                    fileName,
                    fileUri,
                    createdAt,
                    pageCount,
                    ocrStatus,
                    requiresSignature,
                    sourceType,
                    isPending
                ) VALUES (
                    1,
                    'manual-name.pdf',
                    'secure-ref',
                    100,
                    1,
                    'DONE',
                    0,
                    'scan',
                    0
                )
            """.trimIndent())
            close()
        }

        helper.runMigrationsAndValidate(
            TEST_DB,
            20,
            true,
            AppDatabase.MIGRATION_15_16,
            AppDatabase.MIGRATION_16_17,
            AppDatabase.MIGRATION_17_18,
            AppDatabase.MIGRATION_18_19,
            AppDatabase.MIGRATION_19_20
        ).close()

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            21,
            true,
            AppDatabase.MIGRATION_20_21
        )

        db.query("PRAGMA table_info(`documents`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val columns = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                columns += cursor.getString(nameIndex)
            }
            assertTrue(columns.contains("nameSource"))
        }

        db.query("""
            SELECT fileName, nameSource
            FROM documents
            WHERE id = 1
        """.trimIndent()).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("manual-name.pdf", cursor.getString(0))
            assertEquals("USER", cursor.getString(1))
        }
    }

    @Test
    fun migrate21To22AddsNullableAnalysisSignalFingerprintAndAllowsNewWrites() {
        helper.createDatabase(TEST_DB, 21).apply {
            execSQL("""
                INSERT INTO documents (
                    id,
                    fileName,
                    fileUri,
                    createdAt,
                    pageCount,
                    ocrStatus,
                    requiresSignature,
                    sourceType,
                    analysisType,
                    analysisIssuer,
                    analysisConfidence,
                    namingSuppressedFieldCount,
                    isFavorite,
                    isPending,
                    nameSource
                ) VALUES (
                    1,
                    'recognized.pdf',
                    'secure-ref',
                    100,
                    1,
                    'DONE',
                    0,
                    'scan',
                    'BANK',
                    'issuer-key',
                    0.72,
                    0,
                    0,
                    0,
                    'GENERATED'
                )
            """.trimIndent())
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            22,
            true,
            AppDatabase.MIGRATION_21_22
        )

        db.query("PRAGMA table_info(`documents`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val columns = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                columns += cursor.getString(nameIndex)
            }
            assertTrue(columns.contains("analysisSignalFingerprint"))
        }

        db.query("""
            SELECT analysisType, analysisIssuer, analysisSignalFingerprint
            FROM documents
            WHERE id = 1
        """.trimIndent()).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("BANK", cursor.getString(0))
            assertEquals("issuer-key", cursor.getString(1))
            assertNull(cursor.getString(2))
        }

        db.execSQL("""
            INSERT INTO documents (
                id,
                fileName,
                fileUri,
                createdAt,
                pageCount,
                ocrStatus,
                requiresSignature,
                sourceType,
                analysisType,
                analysisIssuer,
                analysisConfidence,
                analysisSignalFingerprint,
                namingSuppressedFieldCount,
                isFavorite,
                isPending,
                nameSource
            ) VALUES (
                2,
                'new-recognized.pdf',
                'secure-ref-2',
                200,
                1,
                'DONE',
                0,
                'scan',
                'INSURANCE',
                'issuer-key',
                0.81,
                'TYPE=INSURANCE|EVIDENCE=KEYWORD:2|ENTITY=NONE|STRUCTURE=NONE|PACK=1|CONFLICT=NONE',
                0,
                0,
                0,
                'GENERATED'
            )
        """.trimIndent())

        db.query("""
            SELECT analysisSignalFingerprint
            FROM documents
            WHERE id = 2
        """.trimIndent()).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(
                "TYPE=INSURANCE|EVIDENCE=KEYWORD:2|ENTITY=NONE|STRUCTURE=NONE|PACK=1|CONFLICT=NONE",
                cursor.getString(0)
            )
        }
    }

    @Test
    fun migrate22To23AddsNullableFileSizeBytesToDocumentsAndPendingSessions() {
        helper.createDatabase(TEST_DB, 22).apply {
            execSQL("""
                INSERT INTO documents (
                    id,
                    fileName,
                    fileUri,
                    createdAt,
                    pageCount,
                    ocrStatus,
                    requiresSignature,
                    sourceType,
                    namingSuppressedFieldCount,
                    isFavorite,
                    isPending,
                    nameSource
                ) VALUES (
                    1,
                    'scan.pdf',
                    'secure-ref',
                    100,
                    2,
                    'NONE',
                    0,
                    'scan',
                    0,
                    0,
                    0,
                    'GENERATED'
                )
            """.trimIndent())
            execSQL("""
                INSERT INTO pending_scan_sessions (
                    sessionId,
                    sourceType,
                    stagedPdfRef,
                    displayName,
                    pageCount,
                    requiresSignature,
                    status,
                    createdAt,
                    updatedAt
                ) VALUES (
                    'session-1',
                    'IMPORT',
                    'staged/import.pdf',
                    'Import.pdf',
                    3,
                    0,
                    'READY_FOR_REVIEW',
                    200,
                    210
                )
            """.trimIndent())
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            23,
            true,
            AppDatabase.MIGRATION_22_23
        )

        assertTableHasColumn(db, "documents", "fileSizeBytes")
        assertTableHasColumn(db, "pending_scan_sessions", "fileSizeBytes")

        db.query("SELECT fileSizeBytes FROM documents WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertNull(cursor.getString(0))
        }
        db.query("SELECT fileSizeBytes FROM pending_scan_sessions WHERE sessionId = 'session-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertNull(cursor.getString(0))
        }

        db.execSQL("""
            INSERT INTO documents (
                id,
                fileName,
                fileUri,
                createdAt,
                pageCount,
                fileSizeBytes,
                ocrStatus,
                requiresSignature,
                sourceType,
                namingSuppressedFieldCount,
                isFavorite,
                isPending,
                nameSource
            ) VALUES (
                2,
                'sized.pdf',
                'secure-ref-2',
                300,
                1,
                1536000,
                'NONE',
                0,
                'scan',
                0,
                0,
                0,
                'GENERATED'
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO pending_scan_sessions (
                sessionId,
                sourceType,
                stagedPdfRef,
                displayName,
                pageCount,
                fileSizeBytes,
                requiresSignature,
                status,
                createdAt,
                updatedAt
            ) VALUES (
                'session-2',
                'SCAN',
                'staged/scan.pdf',
                'Scan.pdf',
                1,
                2048,
                0,
                'READY_FOR_REVIEW',
                400,
                410
            )
        """.trimIndent())

        db.query("SELECT fileSizeBytes FROM documents WHERE id = 2").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1536000L, cursor.getLong(0))
        }
        db.query("SELECT fileSizeBytes FROM pending_scan_sessions WHERE sessionId = 'session-2'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(2048L, cursor.getLong(0))
        }
    }

    private fun SupportSQLiteDatabase.createVersion15Schema() {
        execSQL("""
            CREATE TABLE IF NOT EXISTS `documents` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `fileName` TEXT NOT NULL,
                `fileUri` TEXT NOT NULL,
                `thumbnailUri` TEXT,
                `createdAt` INTEGER NOT NULL,
                `pageCount` INTEGER NOT NULL,
                `extractedText` TEXT,
                `ocrStatus` TEXT NOT NULL,
                `folderId` INTEGER,
                `category` TEXT,
                `suggestedName` TEXT,
                `requiresSignature` INTEGER NOT NULL,
                `signatureSourceDocumentId` INTEGER,
                `sourceType` TEXT NOT NULL,
                `analysisType` TEXT,
                `analysisIssuer` TEXT,
                `analysisDate` TEXT,
                `analysisConfidence` REAL,
                `isPending` INTEGER NOT NULL
            )
        """.trimIndent())
        execSQL("""
            CREATE TABLE IF NOT EXISTS `folders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL COLLATE NOCASE,
                `createdAt` INTEGER NOT NULL
            )
        """.trimIndent())
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_folders_name` ON `folders` (`name`)")
        execSQL("""
            CREATE TABLE IF NOT EXISTS `document_ocr_artifacts` (
                `documentId` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `errorCode` TEXT,
                `needsReprocess` INTEGER NOT NULL,
                `lastProcessedAt` INTEGER,
                `sourceKind` TEXT,
                `engine` TEXT,
                `engineVersion` TEXT,
                `artifactVersion` INTEGER NOT NULL,
                `layoutVersion` INTEGER NOT NULL,
                `readingOrderVersion` INTEGER NOT NULL,
                `derivedTextVersion` INTEGER NOT NULL,
                `layoutHash` TEXT,
                `extractedTextHash` TEXT,
                `qualitySummaryJson` TEXT,
                `layoutJson` TEXT,
                `extractedTextSnapshot` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`documentId`),
                FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_artifacts_documentId` ON `document_ocr_artifacts` (`documentId`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_artifacts_status` ON `document_ocr_artifacts` (`status`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_artifacts_layoutHash` ON `document_ocr_artifacts` (`layoutHash`)")
        execSQL("""
            CREATE TABLE IF NOT EXISTS `document_ocr_derived_caches` (
                `documentId` INTEGER NOT NULL,
                `sourceLayoutHash` TEXT NOT NULL,
                `entityExtractorVersion` INTEGER NOT NULL,
                `segmenterVersion` INTEGER NOT NULL,
                `intelligenceVersion` INTEGER NOT NULL,
                `entitiesJson` TEXT,
                `segmentsJson` TEXT,
                `smartSummaryJson` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`documentId`),
                FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_derived_caches_documentId` ON `document_ocr_derived_caches` (`documentId`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_derived_caches_sourceLayoutHash` ON `document_ocr_derived_caches` (`sourceLayoutHash`)")
        execSQL("""
            CREATE TABLE IF NOT EXISTS `document_reminders` (
                `reminderId` TEXT NOT NULL,
                `documentId` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `dueDate` TEXT NOT NULL,
                `reminderOption` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `isPending` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`reminderId`),
                FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_documentId` ON `document_reminders` (`documentId`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_dueDate` ON `document_reminders` (`dueDate`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_isPending` ON `document_reminders` (`isPending`)")
        execSQL("""
            CREATE TABLE IF NOT EXISTS `folder_preferences` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `category` TEXT NOT NULL,
                `folderId` INTEGER NOT NULL,
                `count` INTEGER NOT NULL,
                `lastUsedAt` INTEGER NOT NULL
            )
        """.trimIndent())
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_folder_preferences_category_folderId` ON `folder_preferences` (`category`, `folderId`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_folder_preferences_category` ON `folder_preferences` (`category`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_folder_preferences_folderId` ON `folder_preferences` (`folderId`)")
        execSQL("""
            CREATE TABLE IF NOT EXISTS `document_correction_preferences` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `analysisType` TEXT NOT NULL,
                `normalizedIssuerKey` TEXT NOT NULL,
                `normalizedTitleKey` TEXT NOT NULL,
                `folderId` INTEGER NOT NULL,
                `count` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `lastUsedAt` INTEGER NOT NULL,
                FOREIGN KEY(`folderId`) REFERENCES `folders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_document_correction_preferences_analysisType_normalizedIssuerKey_normalizedTitleKey_folderId` ON `document_correction_preferences` (`analysisType`, `normalizedIssuerKey`, `normalizedTitleKey`, `folderId`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_correction_preferences_analysisType` ON `document_correction_preferences` (`analysisType`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_correction_preferences_folderId` ON `document_correction_preferences` (`folderId`)")
        execSQL("""
            CREATE TABLE IF NOT EXISTS `document_correction_memory_rules` (
                `ruleId` TEXT NOT NULL,
                `analysisType` TEXT NOT NULL,
                `normalizedIssuerKey` TEXT NOT NULL,
                `normalizedTitleKey` TEXT NOT NULL,
                `targetKind` TEXT NOT NULL,
                `targetKey` TEXT NOT NULL,
                `positiveCount` INTEGER NOT NULL,
                `negativeCount` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `lastUsedAt` INTEGER NOT NULL,
                PRIMARY KEY(`ruleId`)
            )
        """.trimIndent())
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_document_correction_memory_rules_analysisType_normalizedIssuerKey_normalizedTitleKey_targetKind_targetKey` ON `document_correction_memory_rules` (`analysisType`, `normalizedIssuerKey`, `normalizedTitleKey`, `targetKind`, `targetKey`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_correction_memory_rules_analysisType_normalizedIssuerKey` ON `document_correction_memory_rules` (`analysisType`, `normalizedIssuerKey`)")
        execSQL("CREATE INDEX IF NOT EXISTS `index_document_correction_memory_rules_targetKind` ON `document_correction_memory_rules` (`targetKind`)")
    }

    private fun assertTableHasColumn(
        db: SupportSQLiteDatabase,
        tableName: String,
        columnName: String
    ) {
        db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == columnName) {
                    return
                }
            }
        }
        throw AssertionError("Expected $tableName to contain $columnName")
    }

    @Test
    fun migrate27To28KeepsOneReminderPerDocumentAndMakesTheIndexUnique() {
        helper.createDatabase(TEST_DB, 27).apply {
            insertReminderMigrationDocument(id = 1, fileName = "Invoice.pdf")
            insertReminderMigrationDocument(id = 2, fileName = "Contract.pdf")
            // Document 1 keeps the earliest due date; document 2 ties on due date and is settled
            // by createdAt, exactly as the migration's ORDER BY promises.
            insertVersion27Reminder("late", documentId = 1, dueDate = "2026-07-01", createdAt = 10)
            insertVersion27Reminder("early", documentId = 1, dueDate = "2026-06-01", createdAt = 90)
            insertVersion27Reminder("newer", documentId = 2, dueDate = "2026-08-01", createdAt = 200)
            insertVersion27Reminder("older", documentId = 2, dueDate = "2026-08-01", createdAt = 100)
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            28,
            true,
            AppDatabase.MIGRATION_27_28
        )

        db.query("SELECT documentId, reminderId FROM document_reminders ORDER BY documentId").use { cursor ->
            assertEquals(2, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals("early", cursor.getString(1))
            assertTrue(cursor.moveToNext())
            assertEquals(2L, cursor.getLong(0))
            assertEquals("older", cursor.getString(1))
        }

        db.query("PRAGMA index_info(`index_document_reminders_documentId`)").use { cursor ->
            assertTrue(cursor.moveToFirst())
        }
        db.query("PRAGMA index_list(`document_reminders`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val uniqueIndex = cursor.getColumnIndex("unique")
            var isUnique = false
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == "index_document_reminders_documentId") {
                    isUnique = cursor.getInt(uniqueIndex) == 1
                }
            }
            assertTrue(isUnique)
        }
    }

    @Test
    fun migrate27To28LeavesASingleReminderPerDocumentUntouched() {
        helper.createDatabase(TEST_DB, 27).apply {
            insertReminderMigrationDocument(id = 1, fileName = "Invoice.pdf")
            insertVersion27Reminder("only", documentId = 1, dueDate = "2026-06-01", createdAt = 10)
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            28,
            true,
            AppDatabase.MIGRATION_27_28
        )

        db.query("SELECT reminderId FROM document_reminders").use { cursor ->
            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals("only", cursor.getString(0))
        }
    }

    private fun SupportSQLiteDatabase.insertReminderMigrationDocument(id: Long, fileName: String) {
        execSQL(
            """
            INSERT INTO documents (
                id, fileName, fileUri, createdAt, pageCount, ocrStatus, requiresSignature,
                sourceType, namingSuppressedFieldCount, isFavorite, isPending, nameSource
            ) VALUES ($id, '$fileName', 'dpdf:$id', 100, 1, 'NONE', 0, 'SCAN', 0, 0, 0, 'USER')
            """.trimIndent()
        )
    }

    @Test
    fun migrate28To29AddsNullableReminderTimeAndKeepsExistingRows() {
        helper.createDatabase(TEST_DB, 28).apply {
            insertReminderMigrationDocument(id = 1, fileName = "Invoice.pdf")
            insertVersion27Reminder("only", documentId = 1, dueDate = "2026-06-01", createdAt = 10)
            close()
        }

        val db = helper.runMigrationsAndValidate(
            TEST_DB,
            29,
            true,
            AppDatabase.MIGRATION_28_29
        )

        assertTableHasColumn(db, "document_reminders", "reminderTime")
        // A migrated row carries no time, which the policy reads as the default 09:00.
        db.query("SELECT reminderId, reminderTime FROM document_reminders").use { cursor ->
            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals("only", cursor.getString(0))
            assertTrue(cursor.isNull(1))
        }
    }

    private fun SupportSQLiteDatabase.insertVersion27Reminder(
        reminderId: String,
        documentId: Long,
        dueDate: String,
        createdAt: Long
    ) {
        execSQL(
            """
            INSERT INTO document_reminders (
                reminderId, documentId, title, dueDate, reminderOption, source, isPending,
                createdAt, updatedAt
            ) VALUES (
                '$reminderId', $documentId, 'Due', '$dueDate', 'ONE_DAY', 'MANUAL', 0,
                $createdAt, $createdAt
            )
            """.trimIndent()
        )
    }

    private companion object {
        const val TEST_DB = "beamdocs-migration-test"
        val PENDING_SCAN_SESSION_COLUMNS = setOf(
            "sessionId",
            "sourceType",
            "stagedPdfRef",
            "displayName",
            "pageCount",
            "requiresSignature",
            "status",
            "documentId",
            "thumbnailRef",
            "errorCode",
            "createdAt",
            "updatedAt",
            "lastOpenedAt",
            "activeLeaseUntil"
        )
    }
}
