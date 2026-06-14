package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.repository.OcrDerivedCacheWrite
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import javax.inject.Inject

class OcrDerivedEntityCacheBuilder @Inject constructor(
    private val entityReader: OcrTextEntityReader,
    private val structuralSegmenter: OcrStructuralSegmenter
) {

    fun build(
        extractedTextSnapshot: String,
        sourceLayoutHash: String,
        layout: CanonicalOcrLayout? = null,
        countryCode: String? = OcrTextEntityReader.DEFAULT_COUNTRY_CODE
    ): OcrDerivedCacheWrite {
        val entities = entityReader.read(extractedTextSnapshot, countryCode).entities
        val segmentsJson = layout?.let { structuralSegmenter.segment(it) }
        return OcrDerivedCacheWrite(
            sourceLayoutHash = sourceLayoutHash,
            entityExtractorVersion = ENTITY_EXTRACTOR_VERSION,
            segmenterVersion = if (segmentsJson != null) {
                OcrStructuralSegmenter.SEGMENTER_VERSION
            } else {
                SEGMENTER_VERSION_NOT_RUN
            },
            intelligenceVersion = INTELLIGENCE_VERSION_NOT_RUN,
            entitiesJson = encodeEntities(entities),
            segmentsJson = segmentsJson,
            smartSummaryJson = null
        )
    }

    private fun encodeEntities(entities: List<OcrTextEntitySpan>): String =
        Json.encodeToString(
            JsonObject.serializer(),
            JsonObject(
                linkedMapOf(
                    "version" to JsonPrimitive(ENTITY_EXTRACTOR_VERSION),
                    "containsRawValues" to JsonPrimitive(false),
                    "entities" to JsonArray(entities.map { it.toJsonObject() })
                )
            )
        )

    private fun OcrTextEntitySpan.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "type" to JsonPrimitive(type.name),
                "startOffset" to JsonPrimitive(startOffset),
                "endOffset" to JsonPrimitive(endOffset),
                "scope" to JsonPrimitive(scope.name)
            )
        )

    companion object {
        const val ENTITY_EXTRACTOR_VERSION = 1
        const val SEGMENTER_VERSION_NOT_RUN = 0
        const val INTELLIGENCE_VERSION_NOT_RUN = 0

        fun default(): OcrDerivedEntityCacheBuilder =
            OcrDerivedEntityCacheBuilder(
                entityReader = OcrTextEntityReader.default(),
                structuralSegmenter = OcrStructuralSegmenter()
            )
    }
}
