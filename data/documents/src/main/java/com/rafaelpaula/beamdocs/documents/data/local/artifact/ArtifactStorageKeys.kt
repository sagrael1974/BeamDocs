package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind

/**
 * The one rule that turns an artifact identity into its opaque storage key.
 *
 * Three writers depend on it agreeing exactly — the registry when it mints, the materializer when it
 * moves a legacy file under its key, and the commit reservation when it journals a key before the
 * bytes exist. A second spelling of this rule would not fail a build; it would leave an artifact
 * that nothing can find, so it lives here rather than in each of them.
 *
 * It is part of the storage format: an already-written key must keep resolving.
 */
internal object ArtifactStorageKeys {
    fun of(kind: ArtifactKind, id: ArtifactId): String = "${kind.token}-${id.value}"
}
