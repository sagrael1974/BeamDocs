package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.data.BdbakColumnInventoryTest.Fate.ARCHIVED
import com.rafaelpaula.beamdocs.backup.data.BdbakColumnInventoryTest.Fate.EXCLUDED_D
import com.rafaelpaula.beamdocs.backup.data.BdbakColumnInventoryTest.Fate.EXCLUDED_F
import com.rafaelpaula.beamdocs.backup.data.BdbakColumnInventoryTest.Fate.LOCAL_INFRASTRUCTURE
import com.rafaelpaula.beamdocs.backup.data.BdbakColumnInventoryTest.Fate.RESTORED_LOCALLY
import com.rafaelpaula.beamdocs.backup.data.BdbakColumnInventoryTest.Fate.RETIRED
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BK2a column inventory (all tables classified since BK2b) (DQ10; Development Rules, Backup And Restore Rules): every column of every
 * table in the newest exported Room schema says what a `.bdbak` does with it. A new table or column
 * fails here until it is classified, so a persisted user decision cannot be added without deciding
 * whether the archive carries it. The newest schema is found by number, so a schema 36 is checked
 * without touching this test; a classified column the schema no longer has fails as well.
 *
 * The classification is a review statement, not behaviour: the restore tests prove what
 * [ARCHIVED] and [RESTORED_LOCALLY] columns actually do.
 */
class BdbakColumnInventoryTest {

    enum class Fate {
        /** Carried in the encrypted workspace entry (or as the archived PDF it describes). */
        ARCHIVED,

        /** Rebuilt by restore: new ids, remapped refs, a thumbnail or size read from the restored PDF. */
        RESTORED_LOCALLY,

        /** DQ10 D: OCR text and analysis; the OCR queued after the restore produces it again. */
        EXCLUDED_D,

        /** DQ10 F: drafts and pending sessions, never part of the committed library. */
        EXCLUDED_F,

        /** Artifact bookkeeping of this install. */
        LOCAL_INFRASTRUCTURE,

        /** Kept only because removing it would rebuild the table; nothing reads or writes it (`SignedCopyColumnRetiredTest`). */
        RETIRED
    }

    @Test
    fun everyColumnOfTheNewestSchemaIsClassified() {
        val schema = newestSchema()

        assertEquals(
            "Classify each new column in BdbakColumnInventoryTest (DQ10) and remove each stale one " +
                "(schema ${schema.name}).",
            emptyList<String>(),
            differences(columnsOf(schema.readText()))
        )
    }

    /** The gate itself: an unclassified column in a copy of the schema is reported by name. */
    @Test
    fun anUnclassifiedColumnInACopyOfTheSchemaIsReported() {
        val root = Json.parseToJsonElement(newestSchema().readText()).jsonObject
        val database = root.getValue("database").jsonObject
        val entities = database.getValue("entities").jsonArray.map { entity ->
            val table = entity.jsonObject
            if (table.getValue("tableName").jsonPrimitive.content != "documents") return@map table
            val fields = table.getValue("fields").jsonArray + JsonObject(mapOf("columnName" to JsonPrimitive("userChoice")))
            JsonObject(table + ("fields" to JsonArray(fields)))
        }
        val copy = JsonObject(root + ("database" to JsonObject(database + ("entities" to JsonArray(entities)))))

        assertEquals(listOf("unclassified documents.userChoice"), differences(columnsOf(copy.toString())))
    }

    private fun differences(columns: Set<String>): List<String> {
        val classified = INVENTORY.flatMap { (table, fates) -> fates.keys.map { "$table.$it" } }.toSet()
        return (columns - classified).sorted().map { "unclassified $it" } +
            (classified - columns).sorted().map { "stale $it" }
    }

    private fun columnsOf(schemaJson: String): Set<String> =
        Json.parseToJsonElement(schemaJson).jsonObject.getValue("database").jsonObject
            .getValue("entities").jsonArray.flatMap { entity ->
                val table = entity.jsonObject.getValue("tableName").jsonPrimitive.content
                entity.jsonObject.getValue("fields").jsonArray.map { field ->
                    "$table.${field.jsonObject.getValue("columnName").jsonPrimitive.content}"
                }
            }.toSet()

    private fun newestSchema(): File {
        val repoRoot = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .first { File(it, "settings.gradle.kts").isFile }
        val schemas = File(repoRoot, "data/documents/schemas/com.rafaelpaula.beamdocs.documents.data.local.AppDatabase")
        val newest = schemas.listFiles().orEmpty().filter { it.name.matches(Regex("\\d+\\.json")) }
            .maxByOrNull { it.nameWithoutExtension.toInt() }
        assertTrue("no exported Room schema under $schemas", newest != null)
        return requireNotNull(newest)
    }

    private companion object {
        fun table(fate: Fate, vararg columns: String): Map<String, Fate> = columns.associateWith { fate }

        val INVENTORY: Map<String, Map<String, Fate>> = mapOf(
            "documents" to mapOf(
                "id" to RESTORED_LOCALLY,
                "fileName" to ARCHIVED,
                "fileUri" to RESTORED_LOCALLY,
                "thumbnailUri" to RESTORED_LOCALLY,
                "createdAt" to ARCHIVED,
                "pageCount" to RESTORED_LOCALLY,
                "fileSizeBytes" to RESTORED_LOCALLY,
                "extractedText" to EXCLUDED_D,
                "ocrStatus" to EXCLUDED_D,
                "folderId" to RESTORED_LOCALLY,
                // Archived only as a manual type (typeSource = USER); an AUTO value is analysis (D).
                "category" to ARCHIVED,
                "suggestedName" to EXCLUDED_D,
                "requiresSignature" to ARCHIVED,
                "signatureSourceDocumentId" to RETIRED,
                "sourceType" to ARCHIVED,
                // Archived only as a manual type (typeSource = USER); an AUTO value is analysis (D).
                "analysisType" to ARCHIVED,
                "analysisIssuer" to EXCLUDED_D,
                "analysisDate" to EXCLUDED_D,
                "analysisConfidence" to EXCLUDED_D,
                "analysisSignalFingerprint" to EXCLUDED_D,
                "namingFinalPrivacyBand" to EXCLUDED_D,
                "namingSuppressedFieldCount" to EXCLUDED_D,
                "suggestedNameBasis" to EXCLUDED_D,
                "isFavorite" to ARCHIVED,
                "isPending" to EXCLUDED_F,
                "pendingSessionId" to EXCLUDED_F,
                "nameSource" to ARCHIVED,
                "typeSource" to ARCHIVED,
                "revisionNumber" to ARCHIVED,
                "currentPdfRef" to RESTORED_LOCALLY,
                "editingPayloadRef" to RESTORED_LOCALLY,
                "signatureSnapshotRef" to RESTORED_LOCALLY,
                // Reserved, never written; a restored row regenerates its thumbnail.
                "sourceThumbnailRef" to RESTORED_LOCALLY
            ),
            "document_ocr_artifacts" to table(
                EXCLUDED_D, "documentId", "status", "errorCode", "needsReprocess", "lastProcessedAt",
                "sourceKind", "engine", "engineVersion", "artifactVersion", "layoutVersion",
                "readingOrderVersion", "derivedTextVersion", "layoutHash", "extractedTextHash",
                "qualitySummaryJson", "layoutJson", "extractedTextSnapshot", "createdAt", "updatedAt"
            ),
            "document_reminders" to table(RESTORED_LOCALLY, "reminderId", "documentId") +
                table(ARCHIVED, "title", "dueDate", "reminderTime", "reminderOption", "source", "createdAt", "updatedAt") +
                table(EXCLUDED_F, "isPending"),
            "folders" to table(RESTORED_LOCALLY, "id") + table(ARCHIVED, "name", "createdAt", "isPinned"),
            // DQ10 B, learning (BK2b): folders travel as archive refs and are remapped on restore.
            "folder_preferences" to table(RESTORED_LOCALLY, "id", "folderId") +
                table(ARCHIVED, "category", "count", "lastUsedAt"),
            "document_correction_preferences" to table(RESTORED_LOCALLY, "id", "folderId") + table(
                ARCHIVED, "analysisType", "normalizedIssuerKey", "normalizedTitleKey", "count", "createdAt", "lastUsedAt"
            ),
            // ruleId is rebuilt from the remapped key; a FOLDER rule's targetKey is archived as a folder ref.
            "document_correction_memory_rules" to table(RESTORED_LOCALLY, "ruleId") + table(
                ARCHIVED, "analysisType", "normalizedIssuerKey", "normalizedTitleKey",
                "targetKind", "targetKey", "positiveCount", "negativeCount", "createdAt", "lastUsedAt"
            ),
            "pending_scan_sessions" to table(
                EXCLUDED_F, "sessionId", "sourceType", "stagedPdfRef", "displayName", "pageCount",
                "fileSizeBytes", "requiresSignature", "status", "documentId", "thumbnailRef", "errorCode",
                "createdAt", "updatedAt", "lastOpenedAt", "activeLeaseUntil"
            ),
            "artifact_registry" to table(
                LOCAL_INFRASTRUCTURE, "artifactId", "kind", "state", "storageKey", "ownerType", "ownerId", "updatedAt"
            ),
            "artifact_commit_journal" to table(
                LOCAL_INFRASTRUCTURE, "intentId", "artifactId", "kind", "storageKey", "createdAt"
            )
        )
    }
}
