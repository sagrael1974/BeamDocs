package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.sqlite.db.SupportSQLiteDatabase
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.file.SecureTextArtifactNaming

/**
 * The 23 → 24 step: create the registry table and mint one `MIGRATION_PENDING` row per legacy
 * locator (ADR-3).
 *
 * **No filesystem access.** Room migrations run in a transaction and filesystem operations do not,
 * so this renames nothing, moves nothing and checks the existence of nothing. It only reads the
 * legacy columns and writes rows that point back at them. Everything on disk is untouched; slice 4E
 * does that work afterwards, one artifact at a time.
 *
 * **Idempotent and restart-safe.** Each locator's `SELECT` excludes owners the registry already
 * covers, and the insert is `OR IGNORE` behind the unique index on `(ownerType, ownerId)`. Re-running
 * the step — after a rollback, a crash, or a repeated upgrade path — mints nothing twice.
 */
internal class ArtifactRegistryMigration(
    private val idFactory: ArtifactIdFactory,
    private val nowMillis: () -> Long
) {

    fun createRegistryTable(db: SupportSQLiteDatabase) {
        db.execSQL(CREATE_TABLE)
        db.execSQL(CREATE_STATE_INDEX)
        db.execSQL(CREATE_OWNER_INDEX)
    }

    fun mintPendingRefs(db: SupportSQLiteDatabase) {
        val now = nowMillis()
        LOCATORS.forEach { locator -> mintFor(db, locator, now) }
    }

    /**
     * Owner keys are collected before the first insert: the `NOT EXISTS` guard reads the very table
     * the inserts write to, so iterating a live cursor over it would make the result depend on
     * SQLite's isolation behaviour rather than on the data.
     */
    private fun mintFor(db: SupportSQLiteDatabase, locator: LegacyLocator, now: Long) {
        val ownerIds = mutableListOf<String>()
        db.query(locator.selectSql(), arrayOf<Any>(locator.ownerType.name)).use { cursor ->
            while (cursor.moveToNext()) {
                cursor.getString(0)?.takeIf { it.isNotBlank() }?.let(ownerIds::add)
            }
        }

        ownerIds.forEach { ownerId ->
            db.execSQL(
                INSERT_ROW,
                arrayOf(
                    idFactory.newId().value,
                    locator.ownerType.kind.token,
                    ArtifactState.MIGRATION_PENDING.name,
                    locator.ownerType.name,
                    ownerId,
                    now
                )
            )
        }
    }

    /**
     * One legacy locator column. [valueFilter] narrows the rows that hold a stored artifact at all:
     * the OCR columns hold either a path or the text inline, and only the former gets a ref.
     */
    private data class LegacyLocator(
        val ownerType: ArtifactOwnerType,
        val table: String,
        val idColumn: String,
        val valueColumn: String,
        val valueFilter: String = ""
    ) {
        fun selectSql(): String = buildString {
            append("SELECT CAST(`$table`.`$idColumn` AS TEXT) FROM `$table` ")
            append("WHERE `$valueColumn` IS NOT NULL AND TRIM(`$valueColumn`) <> '' ")
            if (valueFilter.isNotEmpty()) append("AND $valueFilter ")
            append("AND NOT EXISTS (SELECT 1 FROM `$TABLE_NAME` AS r ")
            append("WHERE r.`ownerType` = ? AND r.`ownerId` = CAST(`$table`.`$idColumn` AS TEXT))")
        }
    }

    private companion object {
        const val TABLE_NAME = "artifact_registry"

        const val CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS `artifact_registry` (" +
                "`artifactId` TEXT NOT NULL, " +
                "`kind` TEXT NOT NULL, " +
                "`state` TEXT NOT NULL, " +
                "`ownerType` TEXT, " +
                "`ownerId` TEXT, " +
                "`updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`artifactId`))"

        const val CREATE_STATE_INDEX =
            "CREATE INDEX IF NOT EXISTS `index_artifact_registry_state` " +
                "ON `artifact_registry` (`state`)"

        const val CREATE_OWNER_INDEX =
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_artifact_registry_ownerType_ownerId` " +
                "ON `artifact_registry` (`ownerType`, `ownerId`)"

        const val INSERT_ROW =
            "INSERT OR IGNORE INTO `artifact_registry` " +
                "(`artifactId`, `kind`, `state`, `ownerType`, `ownerId`, `updatedAt`) " +
                "VALUES (?, ?, ?, ?, ?, ?)"

        /**
         * A stored text artifact is `<filesDir>/SecureTextArtifacts/document_<id>_<kind>.bdtxt`.
         * The pattern anchors both the directory and the extension, so inline JSON — which is what
         * the same column holds otherwise — never matches.
         */
        val SECURE_TEXT_ARTIFACT_PATTERN =
            "%/${SecureTextArtifactNaming.DIRECTORY}/%.${SecureTextArtifactNaming.EXTENSION}"

        val LOCATORS: List<LegacyLocator> = listOf(
            LegacyLocator(
                ownerType = ArtifactOwnerType.DOCUMENT_PDF,
                table = "documents",
                idColumn = "id",
                valueColumn = "fileUri"
            ),
            LegacyLocator(
                ownerType = ArtifactOwnerType.DOCUMENT_THUMBNAIL,
                table = "documents",
                idColumn = "id",
                valueColumn = "thumbnailUri"
            ),
            LegacyLocator(
                ownerType = ArtifactOwnerType.PENDING_SCAN_PDF,
                table = "pending_scan_sessions",
                idColumn = "sessionId",
                valueColumn = "stagedPdfRef"
            ),
            LegacyLocator(
                ownerType = ArtifactOwnerType.PENDING_SCAN_THUMBNAIL,
                table = "pending_scan_sessions",
                idColumn = "sessionId",
                valueColumn = "thumbnailRef"
            ),
            ocrLocator(ArtifactOwnerType.DOCUMENT_OCR_LAYOUT, "layoutJson"),
            ocrLocator(ArtifactOwnerType.DOCUMENT_OCR_TEXT_SNAPSHOT, "extractedTextSnapshot"),
            ocrLocator(ArtifactOwnerType.DOCUMENT_OCR_QUALITY_SUMMARY, "qualitySummaryJson")
        )

        fun ocrLocator(ownerType: ArtifactOwnerType, valueColumn: String) = LegacyLocator(
            ownerType = ownerType,
            table = "document_ocr_artifacts",
            idColumn = "documentId",
            valueColumn = valueColumn,
            valueFilter = "`$valueColumn` LIKE '$SECURE_TEXT_ARTIFACT_PATTERN'"
        )
    }
}
