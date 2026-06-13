package com.rafaelpaula.beamdocs.documents.data.worker

import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimberOcrFlowObserver @Inject constructor(
    private val privacyLogger: PrivacyLogger
) : OcrFlowObserver {

    override fun record(documentId: Long, event: OcrFlowEvent, metadata: Map<String, String>) {
        val safeMetadata = metadata +
            ("documentRef" to DocumentRef.fromId(documentId).asMetadataValue().asLogValue())
        privacyLogger.debug(
            code = SafeErrorCode.of("ocr_${event.name.lowercase()}"),
            metadata = PrivacyMetadata.fromAllowlistedStrings(safeMetadata)
        )
    }
}
