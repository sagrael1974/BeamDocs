package com.rafaelpaula.beamdocs.core.privacy

@JvmInline
value class DocumentRef private constructor(private val id: Long) {
    fun asMetadataValue(): PrivacySafeString = PrivacySafeString.safe("present")

    override fun toString(): String = REDACTED

    companion object {
        fun fromId(id: Long): DocumentRef = DocumentRef(id)

        private const val REDACTED = "[document-ref]"
    }
}
