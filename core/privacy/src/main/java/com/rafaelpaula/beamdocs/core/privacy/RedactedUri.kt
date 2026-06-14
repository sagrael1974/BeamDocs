package com.rafaelpaula.beamdocs.core.privacy

import android.net.Uri

@JvmInline
value class RedactedUri private constructor(
    private val value: String
) {
    fun asLogValue(): String = value

    override fun toString(): String = value

    companion object {
        private val SAFE_SCHEME = Regex("[A-Za-z][A-Za-z0-9+.-]{0,31}")

        fun from(uri: Uri): RedactedUri {
            val scheme = runCatching { uri.scheme }
                .getOrNull()
                ?.takeIf { it.matches(SAFE_SCHEME) }
            return RedactedUri(if (scheme == null) "[uri]" else "uri:$scheme")
        }
    }
}
