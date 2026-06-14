package com.rafaelpaula.beamdocs.core.privacy

@JvmInline
value class PrivacySafeString private constructor(private val value: String) {
    fun asLogValue(): String = value

    override fun toString(): String = REDACTED

    companion object {
        private val SafeValueRegex = Regex("[A-Za-z0-9_.:-]{1,80}")
        private const val REDACTED = "[redacted]"

        fun safe(value: String): PrivacySafeString {
            require(value.matches(SafeValueRegex)) { "Unsafe privacy log value" }
            return PrivacySafeString(value)
        }

        fun fromAllowlisted(value: String): PrivacySafeString =
            if (value.matches(SafeValueRegex)) {
                PrivacySafeString(value)
            } else {
                PrivacySafeString(REDACTED)
            }

        fun count(value: Int): PrivacySafeString = safe(value.coerceAtLeast(0).toString())

        fun count(value: Long): PrivacySafeString = safe(value.coerceAtLeast(0L).toString())

        fun flag(value: Boolean): PrivacySafeString = safe(value.toString())
    }
}
