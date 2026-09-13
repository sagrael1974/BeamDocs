package com.rafaelpaula.beamdocs.core.ocr

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest

object CanonicalOcrLayoutCodec {
    private val json = Json {
        prettyPrint = false
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun encode(layout: CanonicalOcrLayout): String =
        json.encodeToString(JsonObject.serializer(), layout.toJsonObject())

    fun decode(encoded: String): CanonicalOcrLayout {
        val root = json.parseToJsonElement(encoded).jsonObject
        return CanonicalOcrLayout(
            layoutVersion = root.intField("layoutVersion") ?: CanonicalOcrLayoutContract.LAYOUT_VERSION,
            readingOrderVersion = root.intField("readingOrderVersion")
                ?: CanonicalOcrLayoutContract.READING_ORDER_VERSION,
            pages = root.arrayField("pages").map { it.jsonObject.toPage() },
            coverage = (root["coverage"] as? JsonObject)?.toCoverage()
        )
    }

    fun layoutHash(layout: CanonicalOcrLayout): String =
        sha256(encode(layout))

    fun extractedTextHash(text: String): String =
        sha256(text.trim())

    private fun CanonicalOcrLayout.toJsonObject(): JsonObject {
        val fields = linkedMapOf<String, JsonElement>(
            "layoutVersion" to JsonPrimitive(layoutVersion),
            "readingOrderVersion" to JsonPrimitive(readingOrderVersion),
            "pages" to JsonArray(pages.map { it.toJsonObject() })
        )
        // Unknown coverage is left out rather than written as null, so such a layout keeps its
        // encoding and hash.
        coverage?.let { fields["coverage"] = it.toJsonObject() }
        return JsonObject(fields)
    }

    private fun OcrExtractionCoverage.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "totalPages" to JsonPrimitive(totalPages),
                "pages" to JsonArray(
                    pages.map { page ->
                        JsonObject(
                            linkedMapOf(
                                "pageIndex" to JsonPrimitive(page.pageIndex),
                                "outcome" to JsonPrimitive(page.outcome.name)
                            )
                        )
                    }
                )
            )
        )

    /** Coverage that is unreadable or does not list every page once, in order, decodes as unknown. */
    private fun JsonObject.toCoverage(): OcrExtractionCoverage? {
        val totalPages = intField("totalPages") ?: return null
        val pages = arrayField("pages").map { element ->
            val page = element as? JsonObject ?: return null
            val outcomeName = page.stringField("outcome") ?: return null
            OcrPageCoverage(
                pageIndex = page.intField("pageIndex") ?: return null,
                outcome = enumValues<OcrPageOutcome>().firstOrNull { it.name == outcomeName } ?: return null
            )
        }
        if (pages.map { it.pageIndex } != (0 until totalPages).toList()) return null
        return OcrExtractionCoverage(totalPages = totalPages, pages = pages)
    }

    private fun CanonicalOcrPage.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "pageIndex" to JsonPrimitive(pageIndex),
                "width" to width.toJsonOrNull(),
                "height" to height.toJsonOrNull(),
                "coordUnit" to JsonPrimitive(coordUnit),
                "source" to JsonPrimitive(source),
                "blocks" to JsonArray(blocks.map { it.toJsonObject() })
            )
        )

    private fun CanonicalOcrBlock.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "id" to JsonPrimitive(id),
                "text" to JsonPrimitive(text),
                "bbox" to bbox.toJsonOrNull(),
                "corners" to JsonArray(corners.map { it.toJsonObject() }),
                "angleDeg" to angleDeg.toJsonOrNull(),
                "readingOrderIndex" to JsonPrimitive(readingOrderIndex),
                "source" to JsonPrimitive(source),
                "lines" to JsonArray(lines.map { it.toJsonObject() })
            )
        )

    private fun CanonicalOcrLine.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "id" to JsonPrimitive(id),
                "text" to JsonPrimitive(text),
                "bbox" to bbox.toJsonOrNull(),
                "corners" to JsonArray(corners.map { it.toJsonObject() }),
                "angleDeg" to angleDeg.toJsonOrNull(),
                "readingOrderIndex" to JsonPrimitive(readingOrderIndex),
                "source" to JsonPrimitive(source)
            )
        )

    private fun CanonicalOcrBox.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "left" to JsonPrimitive(left),
                "top" to JsonPrimitive(top),
                "right" to JsonPrimitive(right),
                "bottom" to JsonPrimitive(bottom)
            )
        )

    private fun CanonicalOcrPoint.toJsonObject(): JsonObject =
        JsonObject(
            linkedMapOf(
                "x" to JsonPrimitive(x),
                "y" to JsonPrimitive(y)
            )
        )

    private fun JsonObject.toPage(): CanonicalOcrPage =
        CanonicalOcrPage(
            pageIndex = intField("pageIndex") ?: 0,
            width = nullableIntField("width"),
            height = nullableIntField("height"),
            coordUnit = stringField("coordUnit") ?: CanonicalOcrLayoutContract.COORD_UNIT_UNKNOWN,
            source = stringField("source") ?: OcrExtractionSource.OCR.name,
            blocks = arrayField("blocks").map { it.jsonObject.toBlock() }
        )

    private fun JsonObject.toBlock(): CanonicalOcrBlock =
        CanonicalOcrBlock(
            id = stringField("id").orEmpty(),
            text = stringField("text").orEmpty(),
            bbox = objectField("bbox")?.toBox(),
            corners = arrayField("corners").map { it.jsonObject.toPoint() },
            angleDeg = nullableFloatField("angleDeg"),
            readingOrderIndex = intField("readingOrderIndex") ?: 0,
            source = stringField("source") ?: OcrExtractionSource.OCR.name,
            lines = arrayField("lines").map { it.jsonObject.toLine() }
        )

    private fun JsonObject.toLine(): CanonicalOcrLine =
        CanonicalOcrLine(
            id = stringField("id").orEmpty(),
            text = stringField("text").orEmpty(),
            bbox = objectField("bbox")?.toBox(),
            corners = arrayField("corners").map { it.jsonObject.toPoint() },
            angleDeg = nullableFloatField("angleDeg"),
            readingOrderIndex = intField("readingOrderIndex") ?: 0,
            source = stringField("source") ?: OcrExtractionSource.OCR.name
        )

    private fun JsonObject.toBox(): CanonicalOcrBox =
        CanonicalOcrBox(
            left = floatField("left") ?: 0f,
            top = floatField("top") ?: 0f,
            right = floatField("right") ?: 0f,
            bottom = floatField("bottom") ?: 0f
        )

    private fun JsonObject.toPoint(): CanonicalOcrPoint =
        CanonicalOcrPoint(
            x = floatField("x") ?: 0f,
            y = floatField("y") ?: 0f
        )

    private fun Int?.toJsonOrNull(): JsonElement = this?.let { JsonPrimitive(it) } ?: JsonNull

    private fun Float?.toJsonOrNull(): JsonElement = this?.let { JsonPrimitive(it) } ?: JsonNull

    private fun CanonicalOcrBox?.toJsonOrNull(): JsonElement =
        this?.toJsonObject() ?: JsonNull

    private fun JsonObject.arrayField(name: String): List<JsonElement> =
        this[name]?.takeUnless { it is JsonNull }?.jsonArray?.toList() ?: emptyList()

    private fun JsonObject.objectField(name: String): JsonObject? =
        this[name]?.takeUnless { it is JsonNull }?.jsonObject

    private fun JsonObject.intField(name: String): Int? =
        this[name]?.takeUnless { it is JsonNull }?.jsonPrimitive?.intOrNull

    private fun JsonObject.nullableIntField(name: String): Int? = intField(name)

    private fun JsonObject.floatField(name: String): Float? =
        this[name]?.takeUnless { it is JsonNull }?.jsonPrimitive?.floatOrNull

    private fun JsonObject.nullableFloatField(name: String): Float? = floatField(name)

    private fun JsonObject.stringField(name: String): String? =
        this[name]?.takeUnless { it is JsonNull }?.jsonPrimitive?.content

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { "%02x".format(it) }
    }
}
