package com.rafaelpaula.beamdocs.documents.data.worker

import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class TimberOcrFlowObserver @Inject constructor() : OcrFlowObserver {

    override fun record(documentId: Long, event: OcrFlowEvent, metadata: Map<String, String>) {
        if (metadata.isEmpty()) {
            Timber.d("OCR flow documentId=$documentId event=$event")
        } else {
            Timber.d("OCR flow documentId=$documentId event=$event metadata=${metadata.toSortedMap()}")
        }
    }
}
