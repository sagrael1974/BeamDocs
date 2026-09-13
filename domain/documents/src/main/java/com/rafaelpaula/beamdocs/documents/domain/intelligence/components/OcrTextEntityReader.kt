package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayout
import javax.inject.Inject

class OcrTextEntityReader @Inject constructor(
    private val layoutFormatter: OcrTextLayoutFormatter,
    private val entityDetectorRegistry: OcrTextEntityDetectorRegistry
) {

    fun read(
        rawText: String,
        countryCode: String? = DEFAULT_COUNTRY_CODE
    ): OcrTextEntityReadResult {
        val layout = layoutFormatter.format(rawText)
        return read(layout, countryCode)
    }

    fun read(
        documentText: OcrDocumentText,
        countryCode: String? = DEFAULT_COUNTRY_CODE
    ): OcrTextEntityReadResult {
        val layout = layoutFormatter.format(documentText)
        return read(layout, countryCode)
    }

    /** Entities of an already formatted layout; their offsets index [OcrTextLayout.plainText] as given. */
    fun read(
        layout: OcrTextLayout,
        countryCode: String? = DEFAULT_COUNTRY_CODE
    ): OcrTextEntityReadResult =
        OcrTextEntityReadResult(
            layout = layout,
            entities = entityDetectorRegistry.detect(layout, countryCode)
        )

    companion object {
        const val DEFAULT_COUNTRY_CODE = "PL"

        fun default(): OcrTextEntityReader =
            OcrTextEntityReader(
                layoutFormatter = OcrTextLayoutFormatter(),
                entityDetectorRegistry = OcrTextEntityDetectorRegistry.default()
            )
    }
}

data class OcrTextEntityReadResult(
    val layout: OcrTextLayout,
    val entities: List<OcrTextEntitySpan>
)
