package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import org.junit.Assert.assertEquals
import java.io.File
import java.util.UUID

/**
 * Creates an encrypted document through the store's real key-addressed API and removes the
 * plaintext [source], the way the retired in-place encryption ended. Returns the document's path.
 */
internal fun EncryptedSecureDocumentStore.encryptedDocumentFrom(source: File): String {
    val key = UUID.randomUUID().toString()
    assertEquals(
        SecureArtifactCopyResult.Created,
        copyArtifactToStorageKey(source.absolutePath, key, ArtifactKind.DOCUMENT_PDF)
    )
    source.delete()
    return requireNotNull(artifactPath(key, ArtifactKind.DOCUMENT_PDF))
}
