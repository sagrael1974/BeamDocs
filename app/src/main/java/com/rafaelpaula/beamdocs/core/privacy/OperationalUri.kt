package com.rafaelpaula.beamdocs.core.privacy

import android.net.Uri

/**
 * URI allowed only at Android operation boundaries. Its default string
 * representation is redacted so accidental logs or state dumps do not leak SAF
 * providers, document IDs, local paths or filenames.
 */
class OperationalUri private constructor(
    private val uri: Uri
) {
    fun unwrapForOperation(): Uri = uri

    fun redacted(): RedactedUri = RedactedUri.from(uri)

    /**
     * Compatibility-only escape hatch for persisted SAF permissions. Do not use
     * for logs, UI state, navigation args or analytics metadata.
     */
    fun rawPersistablePermissionTokenForSafGrant(): String = uri.toString()

    override fun toString(): String = redacted().asLogValue()

    companion object {
        fun from(uri: Uri): OperationalUri = OperationalUri(uri)

        fun fromPersistedSafToken(token: String): OperationalUri =
            OperationalUri(Uri.parse(token))
    }
}
