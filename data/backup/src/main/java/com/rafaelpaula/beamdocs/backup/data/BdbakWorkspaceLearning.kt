package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.BackupLearningSnapshot
import com.rafaelpaula.beamdocs.documents.data.repository.CorrectionMemoryRepositoryImpl.Companion.TARGET_KIND_FOLDER
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredCorrectionPreferenceWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredCorrectionRuleWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredFolderPreferenceWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredLearningWrite
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * DQ10 group B (BK2b): Smart Organization learning inside workspace payload v3 (format v4, no
 * format bump). Folders travel only as the archive's positional folder refs, never as ids - also a
 * FOLDER rule's [BdbakLearningRule.targetKey]. `ruleId` is not archived; restore rebuilds it.
 *
 * Issuer and title keys come from document content: they live only in the encrypted workspace
 * entry, and every record redacts itself in `toString`.
 */
internal data class BdbakWorkspaceLearning(
    val correctionRules: List<BdbakLearningRule> = emptyList(),
    val correctionPreferences: List<BdbakLearningCorrectionPreference> = emptyList(),
    val folderPreferences: List<BdbakLearningFolderPreference> = emptyList()
) {
    fun toRestoredWrite(): RestoredLearningWrite = RestoredLearningWrite(
        correctionRules = correctionRules.map { rule ->
            RestoredCorrectionRuleWrite(
                analysisType = rule.analysisType,
                normalizedIssuerKey = rule.normalizedIssuerKey,
                normalizedTitleKey = rule.normalizedTitleKey,
                targetKind = rule.targetKind,
                targetKey = rule.targetKey,
                positiveCount = rule.positiveCount,
                negativeCount = rule.negativeCount,
                createdAt = rule.createdAt,
                lastUsedAt = rule.lastUsedAt
            )
        },
        correctionPreferences = correctionPreferences.map { preference ->
            RestoredCorrectionPreferenceWrite(
                analysisType = preference.analysisType,
                normalizedIssuerKey = preference.normalizedIssuerKey,
                normalizedTitleKey = preference.normalizedTitleKey,
                folderRef = preference.folderRef,
                count = preference.count,
                createdAt = preference.createdAt,
                lastUsedAt = preference.lastUsedAt
            )
        },
        folderPreferences = folderPreferences.map { preference ->
            RestoredFolderPreferenceWrite(
                category = preference.category,
                folderRef = preference.folderRef,
                count = preference.count,
                lastUsedAt = preference.lastUsedAt
            )
        }
    )

    companion object {
        /**
         * Every folder id in [learning] must have a ref: the snapshot reads folders and learning in
         * one transaction and already drops rows whose folder is gone. A missing ref fails the
         * export instead of writing an archive whose restore would refuse it.
         */
        fun of(learning: BackupLearningSnapshot, folderRefById: Map<Long, String>): BdbakWorkspaceLearning {
            fun ref(folderId: Long): String = checkNotNull(folderRefById[folderId]) { "Learning row without a folder ref." }
            return BdbakWorkspaceLearning(
                correctionRules = learning.correctionRules.map { rule ->
                    BdbakLearningRule(
                        analysisType = rule.analysisType,
                        normalizedIssuerKey = rule.normalizedIssuerKey,
                        normalizedTitleKey = rule.normalizedTitleKey,
                        targetKind = rule.targetKind,
                        targetKey = if (rule.targetKind == TARGET_KIND_FOLDER) ref(rule.targetKey.toLong()) else rule.targetKey,
                        positiveCount = rule.positiveCount,
                        negativeCount = rule.negativeCount,
                        createdAt = rule.createdAt,
                        lastUsedAt = rule.lastUsedAt
                    )
                },
                correctionPreferences = learning.correctionPreferences.map { preference ->
                    BdbakLearningCorrectionPreference(
                        analysisType = preference.analysisType,
                        normalizedIssuerKey = preference.normalizedIssuerKey,
                        normalizedTitleKey = preference.normalizedTitleKey,
                        folderRef = ref(preference.folderId),
                        count = preference.count,
                        createdAt = preference.createdAt,
                        lastUsedAt = preference.lastUsedAt
                    )
                },
                folderPreferences = learning.folderPreferences.map { preference ->
                    BdbakLearningFolderPreference(
                        category = preference.category,
                        folderRef = ref(preference.folderId),
                        count = preference.count,
                        lastUsedAt = preference.lastUsedAt
                    )
                }
            )
        }
    }
}

/** For a FOLDER rule [targetKey] is a folder ref of the same payload. */
internal data class BdbakLearningRule(
    val analysisType: String,
    val normalizedIssuerKey: String,
    val normalizedTitleKey: String,
    val targetKind: String,
    val targetKey: String,
    val positiveCount: Int,
    val negativeCount: Int,
    val createdAt: Long,
    val lastUsedAt: Long
) {
    override fun toString(): String = "BdbakLearningRule(redacted)"
}

internal data class BdbakLearningCorrectionPreference(
    val analysisType: String,
    val normalizedIssuerKey: String,
    val normalizedTitleKey: String,
    val folderRef: String,
    val count: Int,
    val createdAt: Long,
    val lastUsedAt: Long
) {
    override fun toString(): String = "BdbakLearningCorrectionPreference(redacted)"
}

internal data class BdbakLearningFolderPreference(
    val category: String,
    val folderRef: String,
    val count: Int,
    val lastUsedAt: Long
)

/**
 * The `learning` object of payload v3. An absent (or `null`) section is empty: an archive written by
 * a BK2a build has none. A present section is strict: a record that does not parse, a missing or
 * non-string text field, a negative counter, or a folder ref the payload's folders do not declare
 * throws, and the whole payload is refused before anything is written. An empty text value is
 * accepted: the database can hold one, and refusing it would refuse a restore the export allowed.
 */
internal object BdbakWorkspaceLearningJson {
    const val FIELD = "learning"
    private const val RULES = "correctionRules"
    private const val CORRECTION_PREFERENCES = "correctionPreferences"
    private const val FOLDER_PREFERENCES = "folderPreferences"
    private const val ANALYSIS_TYPE = "analysisType"
    private const val ISSUER_KEY = "normalizedIssuerKey"
    private const val TITLE_KEY = "normalizedTitleKey"
    private const val TARGET_KIND = "targetKind"
    private const val TARGET_KEY = "targetKey"
    private const val POSITIVE_COUNT = "positiveCount"
    private const val NEGATIVE_COUNT = "negativeCount"
    private const val FOLDER_REF = "folderRef"
    private const val CATEGORY = "category"
    private const val COUNT = "count"
    private const val CREATED_AT = "createdAt"
    private const val LAST_USED_AT = "lastUsedAt"

    fun encode(learning: BdbakWorkspaceLearning): JsonObject = JsonObject(
        mapOf(
            RULES to JsonArray(learning.correctionRules.map { rule ->
                JsonObject(
                    mapOf(
                        ANALYSIS_TYPE to JsonPrimitive(rule.analysisType),
                        ISSUER_KEY to JsonPrimitive(rule.normalizedIssuerKey),
                        TITLE_KEY to JsonPrimitive(rule.normalizedTitleKey),
                        TARGET_KIND to JsonPrimitive(rule.targetKind),
                        TARGET_KEY to JsonPrimitive(rule.targetKey),
                        POSITIVE_COUNT to JsonPrimitive(rule.positiveCount),
                        NEGATIVE_COUNT to JsonPrimitive(rule.negativeCount),
                        CREATED_AT to JsonPrimitive(rule.createdAt),
                        LAST_USED_AT to JsonPrimitive(rule.lastUsedAt)
                    )
                )
            }),
            CORRECTION_PREFERENCES to JsonArray(learning.correctionPreferences.map { preference ->
                JsonObject(
                    mapOf(
                        ANALYSIS_TYPE to JsonPrimitive(preference.analysisType),
                        ISSUER_KEY to JsonPrimitive(preference.normalizedIssuerKey),
                        TITLE_KEY to JsonPrimitive(preference.normalizedTitleKey),
                        FOLDER_REF to JsonPrimitive(preference.folderRef),
                        COUNT to JsonPrimitive(preference.count),
                        CREATED_AT to JsonPrimitive(preference.createdAt),
                        LAST_USED_AT to JsonPrimitive(preference.lastUsedAt)
                    )
                )
            }),
            FOLDER_PREFERENCES to JsonArray(learning.folderPreferences.map { preference ->
                JsonObject(
                    mapOf(
                        CATEGORY to JsonPrimitive(preference.category),
                        FOLDER_REF to JsonPrimitive(preference.folderRef),
                        COUNT to JsonPrimitive(preference.count),
                        LAST_USED_AT to JsonPrimitive(preference.lastUsedAt)
                    )
                )
            })
        )
    )

    fun decode(element: JsonElement?, folderRefs: Set<String>): BdbakWorkspaceLearning {
        if (element == null || element is JsonNull) return BdbakWorkspaceLearning()
        val root = element.jsonObject
        fun folderRef(record: JsonObject, name: String): String =
            record.text(name).also { require(it in folderRefs) }
        return BdbakWorkspaceLearning(
            correctionRules = root.records(RULES).map { record ->
                val targetKind = record.text(TARGET_KIND)
                BdbakLearningRule(
                    analysisType = record.text(ANALYSIS_TYPE),
                    normalizedIssuerKey = record.text(ISSUER_KEY),
                    normalizedTitleKey = record.text(TITLE_KEY),
                    targetKind = targetKind,
                    targetKey = if (targetKind == TARGET_KIND_FOLDER) folderRef(record, TARGET_KEY) else record.text(TARGET_KEY),
                    positiveCount = record.counter(POSITIVE_COUNT),
                    negativeCount = record.counter(NEGATIVE_COUNT),
                    createdAt = record.number(CREATED_AT),
                    lastUsedAt = record.number(LAST_USED_AT)
                )
            },
            correctionPreferences = root.records(CORRECTION_PREFERENCES).map { record ->
                BdbakLearningCorrectionPreference(
                    analysisType = record.text(ANALYSIS_TYPE),
                    normalizedIssuerKey = record.text(ISSUER_KEY),
                    normalizedTitleKey = record.text(TITLE_KEY),
                    folderRef = folderRef(record, FOLDER_REF),
                    count = record.counter(COUNT),
                    createdAt = record.number(CREATED_AT),
                    lastUsedAt = record.number(LAST_USED_AT)
                )
            },
            folderPreferences = root.records(FOLDER_PREFERENCES).map { record ->
                BdbakLearningFolderPreference(
                    category = record.text(CATEGORY),
                    folderRef = folderRef(record, FOLDER_REF),
                    count = record.counter(COUNT),
                    lastUsedAt = record.number(LAST_USED_AT)
                )
            }
        )
    }

    /** Every list is required inside a present section; each record must be an object. */
    private fun JsonObject.records(name: String): List<JsonObject> =
        requireNotNull(this[name]).jsonArray.map { it.jsonObject }

    /**
     * Present and a JSON string; any value the database can hold is accepted, the empty string
     * included. Export writes the learning tables unchecked, so a stricter rule here would let an
     * archive export fine and then refuse the whole restore. Folder refs are checked by membership.
     */
    private fun JsonObject.text(name: String): String =
        requireNotNull(this[name]?.jsonPrimitive?.takeIf { it.isString }?.contentOrNull)

    private fun JsonObject.number(name: String): Long =
        requireNotNull(this[name]?.jsonPrimitive?.takeIf { !it.isString }?.longOrNull)

    private fun JsonObject.counter(name: String): Int =
        requireNotNull(this[name]?.jsonPrimitive?.takeIf { !it.isString }?.intOrNull?.takeIf { it >= 0 })
}
