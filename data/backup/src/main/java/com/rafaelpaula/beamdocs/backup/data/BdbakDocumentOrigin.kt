package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.documents.domain.model.BDBAK_V4_SOURCE_TYPES
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_RESTORE
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredManualType
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Format v4 (BK2a) carries DQ10 group A in every document record of workspace payload v3. */
internal const val BDBAK_DOCUMENT_ORIGIN_MIN_FORMAT_VERSION = 4
internal const val BDBAK_DOCUMENT_ORIGIN_MIN_PAYLOAD_VERSION = 3

/**
 * The workspace payload version a revision-aware archive must carry: format v3 -> payload v2,
 * format v4 -> payload v3. `null` before v3, where any payload (or none) is accepted, and for any
 * format this reader does not know.
 */
internal fun bdbakRequiredWorkspacePayloadVersion(formatVersion: Int): Int? = when (formatVersion) {
    BDBAK_REVISION_MIN_FORMAT_VERSION -> 2
    BDBAK_DOCUMENT_ORIGIN_MIN_FORMAT_VERSION -> BDBAK_DOCUMENT_ORIGIN_MIN_PAYLOAD_VERSION
    else -> null
}

/**
 * DQ10 group A of one document (BK2a): who owns its name, whether it waits for a signature, how it
 * entered the library, and a manual document type. It lives only in the encrypted workspace entry,
 * never in the plaintext manifest.
 *
 * [manualType] is present only for `typeSource = USER`. An `AUTO` type is analysis (group D,
 * excluded): it never reaches the archive, and the OCR queued after the restore produces it again.
 */
internal data class BdbakDocumentOrigin(
    val nameSource: DocumentNameSource,
    val requiresSignature: Boolean,
    val sourceType: String,
    val manualType: BdbakManualType?
) {
    val restoredManualType: RestoredManualType?
        get() = manualType?.let { RestoredManualType(analysisType = it.analysisType, category = it.category) }

    companion object {
        /**
         * What restore writes for every document of a v1-v3 archive, which carries none of group A.
         * The one place these defaults are chosen; the repository writes what it is given.
         */
        val V1_TO_V3_DEFAULTS = BdbakDocumentOrigin(
            nameSource = DocumentNameSource.USER,
            requiresSignature = false,
            sourceType = SOURCE_TYPE_RESTORE,
            manualType = null
        )

        /**
         * A `sourceType` outside [BDBAK_V4_SOURCE_TYPES] leaves as [SOURCE_TYPE_RESTORE] (BK3), so
         * the app never writes an archive its own reader refuses. The substitute exists only in the
         * archive: the library row keeps its value.
         */
        fun of(document: DocumentItem): BdbakDocumentOrigin = BdbakDocumentOrigin(
            nameSource = document.nameSource,
            requiresSignature = document.requiresSignature,
            sourceType = document.sourceType.takeIf { it in BDBAK_V4_SOURCE_TYPES } ?: SOURCE_TYPE_RESTORE,
            manualType = if (document.typeSource == DocumentTypeSource.USER) {
                // The manual writer always sets both; a row missing one has nothing to carry.
                val analysisType = document.analysisType
                val category = document.category
                if (analysisType != null && category != null) BdbakManualType(analysisType, category) else null
            } else {
                null
            }
        )
    }
}

internal data class BdbakManualType(
    val analysisType: String,
    val category: String
)

/**
 * Group A inside a document record. Decoding is strict: payload v3 needs every field, so a missing
 * or unreadable one throws and the whole payload is refused.
 */
internal object BdbakDocumentOriginJson {
    private const val NAME_SOURCE = "nameSource"
    private const val REQUIRES_SIGNATURE = "requiresSignature"
    private const val SOURCE_TYPE = "sourceType"
    private const val MANUAL_TYPE = "manualType"
    private const val ANALYSIS_TYPE = "analysisType"
    private const val CATEGORY = "category"

    fun encode(origin: BdbakDocumentOrigin): Map<String, JsonElement> = buildMap {
        put(NAME_SOURCE, JsonPrimitive(origin.nameSource.name))
        put(REQUIRES_SIGNATURE, JsonPrimitive(origin.requiresSignature))
        put(SOURCE_TYPE, JsonPrimitive(origin.sourceType))
        origin.manualType?.let { manual ->
            put(
                MANUAL_TYPE,
                JsonObject(mapOf(ANALYSIS_TYPE to JsonPrimitive(manual.analysisType), CATEGORY to JsonPrimitive(manual.category)))
            )
        }
    }

    fun decode(record: JsonObject): BdbakDocumentOrigin {
        val nameSource = requireNotNull(record.string(NAME_SOURCE)).let { name ->
            requireNotNull(DocumentNameSource.entries.firstOrNull { it.name == name })
        }
        return BdbakDocumentOrigin(
            nameSource = nameSource,
            requiresSignature = requireNotNull(record[REQUIRES_SIGNATURE]?.jsonPrimitive?.takeIf { !it.isString }?.booleanOrNull),
            sourceType = requireNotNull(record.string(SOURCE_TYPE)?.takeIf { it in BDBAK_V4_SOURCE_TYPES }),
            manualType = record[MANUAL_TYPE]?.takeIf { it !is JsonNull }?.jsonObject?.let { manual ->
                BdbakManualType(
                    analysisType = requireNotNull(manual.string(ANALYSIS_TYPE)?.takeIf { it.isNotBlank() }),
                    category = requireNotNull(manual.string(CATEGORY)?.takeIf { it.isNotBlank() })
                )
            }
        )
    }

    private fun JsonObject.string(name: String): String? =
        this[name]?.takeIf { it !is JsonNull }?.jsonPrimitive?.takeIf { it.isString }?.contentOrNull
}
