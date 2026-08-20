package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Transitional private locator for a ref that still awaits filesystem materialisation. */
@Entity(tableName = "pending_artifact_locators")
data class PendingArtifactLocatorEntity(
    @PrimaryKey val artifactId: String,
    val locator: String
) {
    override fun toString(): String = "PendingArtifactLocatorEntity(redacted)"
}
