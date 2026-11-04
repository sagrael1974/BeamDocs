package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactOwnerReferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryMigration
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeleteIntentDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeleteIntentEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactEscrowDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingArtifactLocatorEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingSmartSummaryCleanupEntity

@Database(
    entities = [
        DocumentEntity::class,
        DocumentOcrArtifactEntity::class,
        DocumentOcrDerivedCacheEntity::class,
        DocumentReminderEntity::class,
        FolderEntity::class,
        FolderPreferenceEntity::class,
        DocumentCorrectionPreferenceEntity::class,
        DocumentCorrectionMemoryRuleEntity::class,
        PendingScanSessionEntity::class,
        ArtifactRegistryEntity::class,
        ArtifactCommitJournalEntity::class,
        PendingArtifactLocatorEntity::class,
        PendingSmartSummaryCleanupEntity::class,
        LegacyArtifactDeleteIntentEntity::class
    ],
    version = 33,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentsDao(): DocumentsDao
    abstract fun documentOcrArtifactDao(): DocumentOcrArtifactDao
    abstract fun documentReminderDao(): DocumentReminderDao
    abstract fun folderDao(): FolderDao
    abstract fun folderPreferenceDao(): FolderPreferenceDao
    abstract fun documentCorrectionPreferenceDao(): DocumentCorrectionPreferenceDao
    abstract fun pendingScanSessionDao(): PendingScanSessionDao
    abstract fun artifactRegistryDao(): ArtifactRegistryDao
    abstract fun artifactCommitJournalDao(): ArtifactCommitJournalDao
    abstract fun artifactOwnerReferenceDao(): ArtifactOwnerReferenceDao
    abstract fun artifactEscrowDao(): ArtifactEscrowDao
    abstract fun legacyArtifactDeleteIntentDao(): LegacyArtifactDeleteIntentDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN extractedText TEXT")
                db.execSQL("ALTER TABLE documents ADD COLUMN ocrStatus TEXT NOT NULL DEFAULT 'NONE'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Schema 2 already carries extractedText and ocrStatus: MIGRATION_1_2
                // adds both, and a database created at version 2 declares them. The
                // ALTER TABLE statements that used to run here could only ever fail,
                // so they were wrapped in a catch that swallowed every exception.
                // Nothing to do.
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Create folders table with NOCASE for name uniqueness
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `name` TEXT NOT NULL COLLATE NOCASE, 
                        `createdAt` INTEGER NOT NULL
                    )
                """.trimIndent())
                
                // Create unique index for name
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_folders_name` ON `folders` (`name`)")
                
                // Add folderId to documents table (Option B: Simple ALTER TABLE)
                db.execSQL("ALTER TABLE documents ADD COLUMN folderId INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN category TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE documents ADD COLUMN suggestedName TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `folder_preferences` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `folderId` INTEGER NOT NULL,
                        `count` INTEGER NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_folder_preferences_category_folderId` ON `folder_preferences` (`category`, `folderId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_folder_preferences_category` ON `folder_preferences` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_folder_preferences_folderId` ON `folder_preferences` (`folderId`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN requiresSignature INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE documents ADD COLUMN signatureSourceDocumentId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE documents ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'scan'")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN analysisType TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE documents ADD COLUMN analysisIssuer TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE documents ADD COLUMN analysisDate TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE documents ADD COLUMN analysisConfidence REAL DEFAULT NULL")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `document_correction_preferences` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `analysisType` TEXT NOT NULL,
                        `normalizedIssuerKey` TEXT NOT NULL,
                        `normalizedTitleKey` TEXT NOT NULL,
                        `folderId` INTEGER NOT NULL,
                        `count` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastUsedAt` INTEGER NOT NULL,
                        FOREIGN KEY(`folderId`) REFERENCES `folders`(`id`) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_document_correction_preferences_analysisType_normalizedIssuerKey_normalizedTitleKey_folderId` ON `document_correction_preferences` (`analysisType`, `normalizedIssuerKey`, `normalizedTitleKey`, `folderId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_correction_preferences_analysisType` ON `document_correction_preferences` (`analysisType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_correction_preferences_folderId` ON `document_correction_preferences` (`folderId`)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN isPending INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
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
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_document_correction_memory_rules_analysisType_normalizedIssuerKey_normalizedTitleKey_targetKind_targetKey` ON `document_correction_memory_rules` (`analysisType`, `normalizedIssuerKey`, `normalizedTitleKey`, `targetKind`, `targetKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_correction_memory_rules_analysisType_normalizedIssuerKey` ON `document_correction_memory_rules` (`analysisType`, `normalizedIssuerKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_correction_memory_rules_targetKind` ON `document_correction_memory_rules` (`targetKind`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `document_ocr_artifacts` (
                        `documentId` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `errorCode` TEXT DEFAULT NULL,
                        `needsReprocess` INTEGER NOT NULL DEFAULT 0,
                        `lastProcessedAt` INTEGER DEFAULT NULL,
                        `sourceKind` TEXT DEFAULT NULL,
                        `engine` TEXT DEFAULT NULL,
                        `engineVersion` TEXT DEFAULT NULL,
                        `artifactVersion` INTEGER NOT NULL,
                        `layoutVersion` INTEGER NOT NULL,
                        `readingOrderVersion` INTEGER NOT NULL,
                        `derivedTextVersion` INTEGER NOT NULL,
                        `layoutHash` TEXT DEFAULT NULL,
                        `extractedTextHash` TEXT DEFAULT NULL,
                        `qualitySummaryJson` TEXT DEFAULT NULL,
                        `layoutJson` TEXT DEFAULT NULL,
                        `extractedTextSnapshot` TEXT DEFAULT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`documentId`),
                        FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_artifacts_documentId` ON `document_ocr_artifacts` (`documentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_artifacts_status` ON `document_ocr_artifacts` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_artifacts_layoutHash` ON `document_ocr_artifacts` (`layoutHash`)")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `document_ocr_derived_caches` (
                        `documentId` INTEGER NOT NULL,
                        `sourceLayoutHash` TEXT NOT NULL,
                        `entityExtractorVersion` INTEGER NOT NULL,
                        `segmenterVersion` INTEGER NOT NULL,
                        `intelligenceVersion` INTEGER NOT NULL,
                        `entitiesJson` TEXT DEFAULT NULL,
                        `segmentsJson` TEXT DEFAULT NULL,
                        `smartSummaryJson` TEXT DEFAULT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`documentId`),
                        FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_derived_caches_documentId` ON `document_ocr_derived_caches` (`documentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_ocr_derived_caches_sourceLayoutHash` ON `document_ocr_derived_caches` (`sourceLayoutHash`)")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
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
                        FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_documentId` ON `document_reminders` (`documentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_dueDate` ON `document_reminders` (`dueDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_isPending` ON `document_reminders` (`isPending`)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!tableHasColumn(db, "document_reminders", "reminderOffsetDays")) {
                    return
                }

                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `document_reminders_new` (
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
                        FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO `document_reminders_new` (
                        `reminderId`,
                        `documentId`,
                        `title`,
                        `dueDate`,
                        `reminderOption`,
                        `source`,
                        `isPending`,
                        `createdAt`,
                        `updatedAt`
                    )
                    SELECT
                        `reminderId`,
                        `documentId`,
                        `title`,
                        `dueDate`,
                        CASE `reminderOffsetDays`
                            WHEN 0 THEN 'SAME_DAY'
                            WHEN 3 THEN 'THREE_DAYS'
                            WHEN 7 THEN 'SEVEN_DAYS'
                            ELSE 'ONE_DAY'
                        END,
                        `source`,
                        `isPending`,
                        `createdAt`,
                        `updatedAt`
                    FROM `document_reminders`
                """.trimIndent())
                db.execSQL("DROP TABLE `document_reminders`")
                db.execSQL("ALTER TABLE `document_reminders_new` RENAME TO `document_reminders`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_documentId` ON `document_reminders` (`documentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_dueDate` ON `document_reminders` (`dueDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_document_reminders_isPending` ON `document_reminders` (`isPending`)")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE folders ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN namingFinalPrivacyBand TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE documents ADD COLUMN namingSuppressedFieldCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `pending_scan_sessions` (
                        `sessionId` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `stagedPdfRef` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `pageCount` INTEGER NOT NULL,
                        `requiresSignature` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `documentId` INTEGER DEFAULT NULL,
                        `thumbnailRef` TEXT DEFAULT NULL,
                        `errorCode` TEXT DEFAULT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `lastOpenedAt` INTEGER DEFAULT NULL,
                        `activeLeaseUntil` INTEGER DEFAULT NULL,
                        PRIMARY KEY(`sessionId`)
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_scan_sessions_status` ON `pending_scan_sessions` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_scan_sessions_documentId` ON `pending_scan_sessions` (`documentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_scan_sessions_activeLeaseUntil` ON `pending_scan_sessions` (`activeLeaseUntil`)")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN pendingSessionId TEXT DEFAULT NULL")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_documents_pendingSessionId` ON `documents` (`pendingSessionId`)")
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN nameSource TEXT NOT NULL DEFAULT 'USER'")
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN analysisSignalFingerprint TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN fileSizeBytes INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE pending_scan_sessions ADD COLUMN fileSizeBytes INTEGER DEFAULT NULL")
            }
        }

        /**
         * Slice 4B. One-way for the user: no build ships that downgrades back to 23, which is why
         * [artifactRegistryMigration] has to be restart-safe and idempotent rather than merely
         * correct on the happy path.
         */
        val MIGRATION_23_24: Migration = artifactRegistryMigration()

        internal fun artifactRegistryMigration(
            idFactory: ArtifactIdFactory = RandomArtifactIdFactory,
            nowMillis: () -> Long = System::currentTimeMillis
        ): Migration = object : Migration(23, 24) {
            private val step = ArtifactRegistryMigration(idFactory, nowMillis)

            override fun migrate(db: SupportSQLiteDatabase) {
                step.createRegistryTable(db)
                step.mintPendingRefs(db)
            }
        }

        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE artifact_registry ADD COLUMN storageKey TEXT")
            }
        }

        /**
         * Slice S0-c0. The commit journal is the durable "this ref belongs to an unfinished commit"
         * signal that in-process rollback cannot provide. It carries the artifact identity and its
         * opaque storage key only — no path, no file name, no title.
         */
        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `artifact_commit_journal` (
                        `intentId` TEXT NOT NULL,
                        `artifactId` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `storageKey` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`intentId`, `artifactId`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * 4F: retain only unresolved locators in private escrow before callers stop relying on
         * owner columns. This migration deliberately performs SQL only; filesystem copying stayed
         * with the materializer, removed in D3 group 1; the escrow is no longer read.
         */
        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                validateRequiredPendingOwners(db)
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_artifact_locators` " +
                        "(`artifactId` TEXT NOT NULL, `locator` TEXT NOT NULL, PRIMARY KEY(`artifactId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_smart_summary_cleanup` " +
                        "(`documentId` INTEGER NOT NULL, `locator` TEXT NOT NULL, PRIMARY KEY(`documentId`))"
                )
                escrowAndRewritePendingOwners(db)
                db.execSQL(
                    "INSERT OR IGNORE INTO pending_smart_summary_cleanup (documentId, locator) " +
                        "SELECT documentId, smartSummaryJson FROM document_ocr_derived_caches " +
                        "WHERE smartSummaryJson IS NOT NULL AND smartSummaryJson != ''"
                )
                db.execSQL(
                    "CREATE TABLE `document_ocr_derived_caches_new` (" +
                        "`documentId` INTEGER NOT NULL, `sourceLayoutHash` TEXT NOT NULL, " +
                        "`entityExtractorVersion` INTEGER NOT NULL, `segmenterVersion` INTEGER NOT NULL, " +
                        "`intelligenceVersion` INTEGER NOT NULL, `entitiesJson` TEXT, `segmentsJson` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`documentId`), FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON DELETE CASCADE)"
                )
                db.execSQL(
                    "INSERT INTO document_ocr_derived_caches_new " +
                        "(documentId, sourceLayoutHash, entityExtractorVersion, segmenterVersion, intelligenceVersion, entitiesJson, segmentsJson, createdAt, updatedAt) " +
                        "SELECT documentId, sourceLayoutHash, entityExtractorVersion, segmenterVersion, intelligenceVersion, entitiesJson, segmentsJson, createdAt, updatedAt " +
                        "FROM document_ocr_derived_caches"
                )
                db.execSQL("DROP TABLE document_ocr_derived_caches")
                db.execSQL("ALTER TABLE document_ocr_derived_caches_new RENAME TO document_ocr_derived_caches")
                db.execSQL("CREATE INDEX `index_document_ocr_derived_caches_documentId` ON `document_ocr_derived_caches` (`documentId`)")
                db.execSQL("CREATE INDEX `index_document_ocr_derived_caches_sourceLayoutHash` ON `document_ocr_derived_caches` (`sourceLayoutHash`)")
            }

            private fun validateRequiredPendingOwners(db: SupportSQLiteDatabase) {
                requiredOwners.forEach { owner ->
                    val sql = "SELECT COUNT(*) FROM ${owner.table} t WHERE t.${owner.column} IS NOT NULL " +
                        "AND TRIM(t.${owner.column}) != '' AND t.${owner.column} NOT GLOB '${owner.refPattern}' " +
                        "AND NOT EXISTS (SELECT 1 FROM artifact_registry r WHERE r.state = 'MIGRATION_PENDING' " +
                        "AND r.ownerType = '${owner.ownerType}' AND r.ownerId = CAST(t.${owner.idColumn} AS TEXT))"
                    db.query(sql).use { cursor ->
                        check(cursor.moveToFirst() && cursor.getLong(0) == 0L) {
                            "26 to 27 migration found a legacy locator without a pending artifact owner."
                        }
                    }
                }
            }

            private fun escrowAndRewritePendingOwners(db: SupportSQLiteDatabase) {
                allOwners.forEach { owner ->
                    val match = "r.state = 'MIGRATION_PENDING' AND r.ownerType = '${owner.ownerType}' " +
                        "AND r.ownerId = CAST(t.${owner.idColumn} AS TEXT)"
                    db.execSQL(
                        "INSERT OR IGNORE INTO pending_artifact_locators (artifactId, locator) " +
                            "SELECT r.artifactId, t.${owner.column} FROM ${owner.table} t JOIN artifact_registry r ON $match " +
                            "WHERE t.${owner.column} IS NOT NULL AND TRIM(t.${owner.column}) != ''"
                    )
                    db.execSQL(
                        "UPDATE ${owner.table} AS t SET ${owner.column} = (SELECT r.kind || ':' || r.artifactId FROM artifact_registry r WHERE $match) " +
                            "WHERE EXISTS (SELECT 1 FROM artifact_registry r WHERE $match)"
                    )
                }
            }

        }

        /**
         * Slice 3: one document owns exactly one local reminder. Duplicates predate the unique
         * index, so they are collapsed first, keeping the earliest `dueDate`, then the earliest
         * `createdAt`, then the lowest `reminderId` as a stable tie-break. Room runs the whole
         * migration in one transaction, so a device that dies mid-way retries from version 27.
         *
         * Rebuilding the table would not add atomicity here and would risk losing the foreign key
         * or a sibling index, so the index is swapped in place instead.
         */
        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "DELETE FROM document_reminders WHERE reminderId NOT IN (" +
                        "SELECT (SELECT r.reminderId FROM document_reminders r " +
                        "WHERE r.documentId = d.documentId " +
                        "ORDER BY r.dueDate ASC, r.createdAt ASC, r.reminderId ASC LIMIT 1) " +
                        "FROM document_reminders d GROUP BY d.documentId)"
                )
                db.execSQL("DROP INDEX IF EXISTS `index_document_reminders_documentId`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_document_reminders_documentId` " +
                        "ON `document_reminders` (`documentId`)"
                )
            }
        }

        /**
         * Adds the optional local reminder time. A `NULL` keeps the historical behaviour: the
         * reminder fires at 09:00 local time, so no row has to be rewritten and the column needs
         * no default.
         */
        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE document_reminders ADD COLUMN reminderTime TEXT")
            }
        }

        /**
         * Adds the durable journal of legacy artifacts whose owning document is already gone.
         *
         * The table carries no locator and no payload path on purpose - only a random `intentId`
         * that `LegacyDeletionIntentStore` resolves to an encrypted locator outside the database.
         * The migration therefore performs no cryptography: it creates a table, nothing more.
         */
        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `legacy_artifact_delete_intents` (
                        `intentId` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `artifactId` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`intentId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS " +
                        "`index_legacy_artifact_delete_intents_createdAt` " +
                        "ON `legacy_artifact_delete_intents` (`createdAt`)"
                )
            }
        }

        /**
         * Gives every open deletion intent an attempt mark and reorders the queue around it.
         *
         * Recovery leaves an intent open whenever it cannot finish -- a corrupt payload, a target
         * outside the allowed roots, a key that is not available. Those intents were read oldest
         * first, so a few that can never close would fill every batch and no intent written after
         * them would be swept again. The new column records when a pass last looked at an intent;
         * `0` for every existing row means none has been attempted yet, which is the order they
         * were already in.
         *
         * The `createdAt` index goes with it. Nothing reads `createdAt` on its own any more, and
         * the composite index is what the new order needs.
         */
        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `legacy_artifact_delete_intents` " +
                        "ADD COLUMN `lastAttemptAt` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "DROP INDEX IF EXISTS `index_legacy_artifact_delete_intents_createdAt`"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS " +
                        "`index_legacy_artifact_delete_intents_lastAttemptAt_createdAt` " +
                        "ON `legacy_artifact_delete_intents` (`lastAttemptAt`, `createdAt`)"
                )
            }
        }

        /**
         * The origin of a stored Smart name (OCR naming quality plan, slice 4d). Existing rows get
         * NULL, which never qualifies a name as a stand-alone title suggestion.
         */
        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `documents` ADD COLUMN `suggestedNameBasis` TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_32_33: Migration = EditableRevisionMigration

        /**
         * Every migration, in order, as one list.
         *
         * The Hilt provider used to spell the ladder out and so did an upgrade test, which meant a
         * new version had two places to reach and one of them was in `androidTest` where no gate
         * looked. That test opened the real database after climbing to the version that was current
         * when it was written, and Room refused the gap. Whoever adds `MIGRATION_N_N+1` adds it
         * here, and both callers get it.
         */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19,
            MIGRATION_19_20,
            MIGRATION_20_21,
            MIGRATION_21_22,
            MIGRATION_22_23,
            MIGRATION_23_24,
            MIGRATION_24_25,
            MIGRATION_25_26,
            MIGRATION_26_27,
            MIGRATION_27_28,
            MIGRATION_28_29,
            MIGRATION_29_30,
            MIGRATION_30_31,
            MIGRATION_31_32,
            MIGRATION_32_33
        )

        private data class PendingOwner(
            val ownerType: String,
            val table: String,
            val idColumn: String,
            val column: String,
            val refPattern: String
        )

        private val requiredOwners = listOf(
            PendingOwner("DOCUMENT_PDF", "documents", "id", "fileUri", "dpdf:*-*"),
            PendingOwner("DOCUMENT_THUMBNAIL", "documents", "id", "thumbnailUri", "dthumb:*-*"),
            PendingOwner("PENDING_SCAN_PDF", "pending_scan_sessions", "sessionId", "stagedPdfRef", "spdf:*-*"),
            PendingOwner("PENDING_SCAN_THUMBNAIL", "pending_scan_sessions", "sessionId", "thumbnailRef", "dthumb:*-*")
        )

        private val allOwners = requiredOwners + listOf(
            PendingOwner("DOCUMENT_OCR_LAYOUT", "document_ocr_artifacts", "documentId", "layoutJson", "dtext:*-*"),
            PendingOwner("DOCUMENT_OCR_TEXT_SNAPSHOT", "document_ocr_artifacts", "documentId", "extractedTextSnapshot", "dtext:*-*"),
            PendingOwner("DOCUMENT_OCR_QUALITY_SUMMARY", "document_ocr_artifacts", "documentId", "qualitySummaryJson", "dtext:*-*")
        )

        private fun tableHasColumn(
            db: SupportSQLiteDatabase,
            tableName: String,
            columnName: String
        ): Boolean {
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0 && cursor.getString(nameIndex) == columnName) {
                        return true
                    }
                }
            }
            return false
        }
    }
}
