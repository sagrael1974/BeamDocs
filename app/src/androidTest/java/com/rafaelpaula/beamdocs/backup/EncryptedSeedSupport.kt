package com.rafaelpaula.beamdocs.backup

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import java.io.File
import java.util.UUID

/**
 * Seeds an encrypted document through the store's key-addressed API and removes the plaintext
 * [plain] file, the way the retired in-place encryption ended. Returns the document's store path.
 */
internal fun SecureDocumentStore.encryptedDocumentFrom(plain: File): String {
    val key = UUID.randomUUID().toString()
    val result = copyArtifactToStorageKey(plain.absolutePath, key, ArtifactKind.DOCUMENT_PDF)
    check(result == SecureArtifactCopyResult.Created) { "a seeded PDF was not secured: $result" }
    plain.delete()
    return requireNotNull(artifactPath(key, ArtifactKind.DOCUMENT_PDF))
}
