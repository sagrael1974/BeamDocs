package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN

/**
 * DQ10 group A of a plain scanned document, for test payloads written as workspace v3. Its name
 * source and source type differ from [BdbakDocumentOrigin.V1_TO_V3_DEFAULTS], so a test that sees
 * them restored knows they came from the archive.
 */
internal val SCANNED_ORIGIN = BdbakDocumentOrigin(
    nameSource = DocumentNameSource.GENERATED,
    requiresSignature = false,
    sourceType = SOURCE_TYPE_SCAN,
    manualType = null
)
