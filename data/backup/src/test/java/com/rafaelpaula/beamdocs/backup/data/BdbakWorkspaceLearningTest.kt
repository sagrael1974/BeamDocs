package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.BackupCorrectionPreference
import com.rafaelpaula.beamdocs.backup.domain.BackupCorrectionRule
import com.rafaelpaula.beamdocs.backup.domain.BackupFolderPreference
import com.rafaelpaula.beamdocs.backup.domain.BackupLearningSnapshot
import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl.Companion.TARGET_KIND_FOLDER
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl.Companion.TARGET_KIND_TITLE
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** BK2b: DQ10 group B inside workspace payload v3. All keys and names are synthetic. */
class BdbakWorkspaceLearningTest {

    @Test
    fun learningRoundTripsThroughTheCodecWithFoldersAsRefs() {
        val payload = payloadWith(learning())

        val decoded = BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload))

        assertEquals(payload, decoded)
        assertEquals(learning(), requireNotNull(decoded).learning)
    }

    @Test
    fun build_turnsFolderIdsIntoRefsAlsoInsideAFolderRuleTargetKey() {
        val learning = BdbakWorkspacePayloadBuilder.build(
            snapshot = BackupWorkspaceSnapshot(
                documents = emptyList(),
                folders = listOf(FolderItem(id = 41L, name = "Synthetic folder", createdAt = 10L)),
                reminders = emptyList(),
                learning = BackupLearningSnapshot(
                    correctionRules = listOf(
                        backupRule(TARGET_KIND_FOLDER, "41"),
                        backupRule(TARGET_KIND_TITLE, "Synthetic title {date}")
                    ),
                    correctionPreferences = listOf(BackupCorrectionPreference("INVOICE", ISSUER, TITLE, 41L, 3, 1_100L, 6_000L)),
                    folderPreferences = listOf(BackupFolderPreference("finance", 41L, 6, 7_500L))
                )
            ),
            folderRefById = mapOf(41L to "folder_0"),
            documentRefById = emptyMap()
        ).learning

        assertEquals(listOf("folder_0", "Synthetic title {date}"), learning.correctionRules.map { it.targetKey })
        assertEquals("folder_0", learning.correctionPreferences.single().folderRef)
        assertEquals("folder_0", learning.folderPreferences.single().folderRef)
        assertEquals(listOf(4L, 1L, 1_000L, 5_000L), learning.correctionRules.first().let {
            listOf(it.positiveCount.toLong(), it.negativeCount.toLong(), it.createdAt, it.lastUsedAt)
        })
        val text = BdbakWorkspacePayloadCodec.encode(payloadWith(learning)).decodeToString()
        assertFalse("no local folder id reaches the archive", text.contains("\"41\""))
        assertFalse("ruleId is not archived", text.contains("ruleId"))
    }

    /** The snapshot drops orphans; a folder id without a ref fails the export instead. */
    @Test
    fun build_refusesALearningRowWhoseFolderHasNoRef() {
        listOf(
            BackupLearningSnapshot(correctionRules = listOf(backupRule(TARGET_KIND_FOLDER, "99"))),
            BackupLearningSnapshot(correctionPreferences = listOf(BackupCorrectionPreference("INVOICE", ISSUER, TITLE, 99L, 1, 1L, 1L))),
            BackupLearningSnapshot(folderPreferences = listOf(BackupFolderPreference("finance", 99L, 1, 1L)))
        ).forEach { learning ->
            assertThrows(IllegalStateException::class.java) {
                BdbakWorkspaceLearning.of(learning, mapOf(41L to "folder_0"))
            }
        }
    }

    /** An archive written by a BK2a build (`5bc5e9ba`) has payload v3 without the section. */
    @Test
    fun anAbsentOrNullSectionIsEmpty() {
        val withoutSection = edit { it - BdbakWorkspaceLearningJson.FIELD }
        val withNull = edit { it + (BdbakWorkspaceLearningJson.FIELD to JsonNull) }

        listOf(withoutSection, withNull).forEach { bytes ->
            val decoded = requireNotNull(BdbakWorkspacePayloadCodec.decode(bytes))
            assertEquals(BdbakWorkspaceLearning(), decoded.learning)
            assertEquals(1, decoded.folders.size)
        }
    }

    @Test
    fun aPresentButMalformedSectionRefusesTheWholePayload() {
        val cases = mapOf(
            "section is not an object" to learningEdit { JsonPrimitive("x") },
            "a list is missing" to learningEdit { JsonObject(it.jsonObject - "folderPreferences") },
            "a record is not an object" to listEdit("correctionRules") { JsonPrimitive(1) },
            "negative counter" to recordEdit("correctionRules", "negativeCount", JsonPrimitive(-1)),
            "counter as text" to recordEdit("correctionPreferences", "count", JsonPrimitive("3")),
            "missing lastUsedAt" to recordEdit("folderPreferences", "lastUsedAt", null),
            "unknown folder ref in a FOLDER rule" to recordEdit("correctionRules", "targetKey", JsonPrimitive("folder_9")),
            "unknown folder ref in a correction preference" to recordEdit("correctionPreferences", "folderRef", JsonPrimitive("folder_9")),
            "unknown folder ref in a folder preference" to recordEdit("folderPreferences", "folderRef", JsonPrimitive("folder_9"))
        )

        cases.forEach { (name, bytes) -> assertNull(name, BdbakWorkspacePayloadCodec.decode(bytes)) }
    }

    /**
     * The database can hold an empty key (for example `normalizeType("")` returns ""), and export
     * writes the rows unchecked. Such a row must survive export -> decode -> restore write instead
     * of turning the whole archive into INVALID_ARCHIVE.
     */
    @Test
    fun emptyTextValuesTheDatabaseCanHoldRoundTripToTheRestoreWrite() {
        val payload = BdbakWorkspacePayloadBuilder.build(
            snapshot = BackupWorkspaceSnapshot(
                documents = emptyList(),
                folders = listOf(FolderItem(id = 41L, name = "Synthetic folder", createdAt = 10L)),
                reminders = emptyList(),
                learning = BackupLearningSnapshot(
                    correctionRules = listOf(
                        BackupCorrectionRule("", "", "", TARGET_KIND_TITLE, "", 2, 0, 1_000L, 2_000L),
                        BackupCorrectionRule("", "", "", TARGET_KIND_FOLDER, "41", 3, 1, 1_100L, 2_100L)
                    ),
                    correctionPreferences = listOf(BackupCorrectionPreference("", "", "", 41L, 4, 1_200L, 2_200L)),
                    folderPreferences = listOf(BackupFolderPreference("", 41L, 5, 2_300L))
                )
            ),
            folderRefById = mapOf(41L to "folder_0"),
            documentRefById = emptyMap()
        )

        val decoded = requireNotNull(BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload))) {
            "an empty key the database can hold must not refuse the archive"
        }
        val write = decoded.learning.toRestoredWrite()

        assertEquals(
            listOf(listOf("", "", "", TARGET_KIND_TITLE, ""), listOf("", "", "", TARGET_KIND_FOLDER, "folder_0")),
            write.correctionRules.map { listOf(it.analysisType, it.normalizedIssuerKey, it.normalizedTitleKey, it.targetKind, it.targetKey) }
        )
        with(write.correctionPreferences.single()) {
            assertEquals(listOf("", "", "", "folder_0"), listOf(analysisType, normalizedIssuerKey, normalizedTitleKey, folderRef))
        }
        with(write.folderPreferences.single()) {
            assertEquals(listOf("", "folder_0", "5", "2300"), listOf(category, folderRef, "$count", "$lastUsedAt"))
        }
    }

    @Test
    fun aMissingOrNonStringTextFieldIsStillRefused() {
        val cases = mapOf(
            "missing analysisType" to recordEdit("correctionRules", "analysisType", null),
            "issuer key as a number" to recordEdit("correctionRules", "normalizedIssuerKey", JsonPrimitive(7)),
            "title key as null" to recordEdit("correctionPreferences", "normalizedTitleKey", JsonNull),
            "missing category" to recordEdit("folderPreferences", "category", null),
            "category as a boolean" to recordEdit("folderPreferences", "category", JsonPrimitive(true)),
            "empty folder ref" to recordEdit("folderPreferences", "folderRef", JsonPrimitive(""))
        )

        cases.forEach { (name, bytes) -> assertNull(name, BdbakWorkspacePayloadCodec.decode(bytes)) }
    }

    @Test
    fun aNonFolderRuleKeepsItsTargetKeyLiterally() {
        val payload = payloadWith(BdbakWorkspaceLearning(correctionRules = listOf(rule(TARGET_KIND_TITLE, "folder_9"))))

        val decoded = requireNotNull(BdbakWorkspacePayloadCodec.decode(BdbakWorkspacePayloadCodec.encode(payload)))

        assertEquals("folder_9", decoded.learning.correctionRules.single().targetKey)
    }

    /** Payload v1/v2 never had the section; whatever such an entry holds is not read. */
    @Test
    fun anOlderPayloadNeverReadsLearning() {
        val bytes = BdbakWorkspacePayloadCodec.encode(payloadWith(learning()).copy(version = 2))

        assertEquals(BdbakWorkspaceLearning(), requireNotNull(BdbakWorkspacePayloadCodec.decode(bytes)).learning)
    }

    @Test
    fun recordsRedactThemselvesAndTheRestoreWriteKeepsEveryValue() {
        val learning = learning()
        assertFalse(learning.toString().contains(ISSUER))

        val write = learning.toRestoredWrite()

        assertFalse(write.toString().contains(ISSUER))
        with(write.correctionRules.first()) {
            assertEquals(listOf("INVOICE", ISSUER, TITLE, TARGET_KIND_FOLDER, "folder_0"), listOf(analysisType, normalizedIssuerKey, normalizedTitleKey, targetKind, targetKey))
            assertEquals(listOf(4L, 1L, 1_000L, 5_000L), listOf(positiveCount.toLong(), negativeCount.toLong(), createdAt, lastUsedAt))
        }
        with(write.correctionPreferences.single()) {
            assertEquals(listOf("folder_0", "3", "1100", "6000"), listOf(folderRef, "$count", "$createdAt", "$lastUsedAt"))
        }
        with(write.folderPreferences.single()) {
            assertEquals(listOf("finance", "folder_0", "6", "7500"), listOf(category, folderRef, "$count", "$lastUsedAt"))
        }
        assertEquals(2, write.correctionRules.size)
    }

    private fun learning() = BdbakWorkspaceLearning(
        correctionRules = listOf(rule(TARGET_KIND_FOLDER, "folder_0"), rule(TARGET_KIND_TITLE, "Synthetic title {date}")),
        correctionPreferences = listOf(BdbakLearningCorrectionPreference("INVOICE", ISSUER, TITLE, "folder_0", 3, 1_100L, 6_000L)),
        folderPreferences = listOf(BdbakLearningFolderPreference("finance", "folder_0", 6, 7_500L))
    )

    private fun rule(kind: String, targetKey: String) =
        BdbakLearningRule("INVOICE", ISSUER, TITLE, kind, targetKey, 4, 1, 1_000L, 5_000L)

    private fun backupRule(kind: String, targetKey: String) =
        BackupCorrectionRule("INVOICE", ISSUER, TITLE, kind, targetKey, 4, 1, 1_000L, 5_000L)

    private fun payloadWith(learning: BdbakWorkspaceLearning) = BdbakWorkspacePayload(
        folders = listOf(BdbakWorkspaceFolder("folder_0", "Synthetic folder", false, 10L)),
        learning = learning
    )

    private fun edit(change: (JsonObject) -> Map<String, JsonElement>): ByteArray {
        val root = Json.parseToJsonElement(BdbakWorkspacePayloadCodec.encode(payloadWith(learning())).decodeToString()).jsonObject
        return JsonObject(change(root)).toString().toByteArray()
    }

    private fun learningEdit(change: (JsonElement) -> JsonElement) =
        edit { root -> root + (BdbakWorkspaceLearningJson.FIELD to change(root.getValue(BdbakWorkspaceLearningJson.FIELD))) }

    private fun listEdit(list: String, change: (JsonElement) -> JsonElement) =
        learningEdit { section ->
            val records = section.jsonObject.getValue(list) as JsonArray
            JsonObject(section.jsonObject + (list to JsonArray(listOf(change(records.first())) + records.drop(1))))
        }

    private fun recordEdit(list: String, field: String, value: JsonElement?) =
        listEdit(list) { record ->
            val fields = record.jsonObject
            JsonObject(if (value == null) fields - field else fields + (field to value))
        }

    private companion object {
        const val ISSUER = "SYNTHETIC ISSUER"
        const val TITLE = "__NONE__"
    }
}
