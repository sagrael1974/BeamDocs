package com.rafaelpaula.beamdocs.core.privacy

class PrivacyMetadata private constructor(
    private val values: Map<String, PrivacySafeString>
) {
    fun isEmpty(): Boolean = values.isEmpty()

    fun asLogString(): String =
        values.toSortedMap().entries.joinToString(separator = ",") { (key, value) ->
            "$key=${value.asLogValue()}"
        }

    override fun toString(): String = REDACTED

    companion object {
        private val SafeKeyRegex = Regex("[A-Za-z][A-Za-z0-9_]{0,39}")
        private const val REDACTED = "[privacy-metadata]"

        fun empty(): PrivacyMetadata = PrivacyMetadata(emptyMap())

        fun of(vararg pairs: Pair<String, PrivacySafeString>): PrivacyMetadata =
            PrivacyMetadata(
                pairs
                    .onEach { (key, _) -> require(key.matches(SafeKeyRegex)) { "Unsafe privacy metadata key" } }
                    .associate { it }
            )

        fun fromAllowlistedStrings(values: Map<String, String>): PrivacyMetadata =
            PrivacyMetadata(
                values
                    .filterKeys { key -> key.matches(SafeKeyRegex) }
                    .mapValues { (_, value) -> PrivacySafeString.fromAllowlisted(value) }
            )
    }
}
