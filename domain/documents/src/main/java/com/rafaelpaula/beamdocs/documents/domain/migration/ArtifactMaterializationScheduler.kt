package com.rafaelpaula.beamdocs.documents.domain.migration

/** Enqueues the internal 4E pass; it deliberately exposes neither progress nor artifact details. */
interface ArtifactMaterializationScheduler {
    fun enqueue()
}
