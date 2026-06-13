package com.rafaelpaula.beamdocs.core.privacy

@JvmInline
value class SafeErrorCode private constructor(val value: String) {
    override fun toString(): String = value

    companion object {
        val UNKNOWN: SafeErrorCode = SafeErrorCode("unknown")

        private val SafeCodeRegex = Regex("[a-z][a-z0-9_]{0,63}")

        fun of(code: String): SafeErrorCode {
            require(code.matches(SafeCodeRegex)) { "Unsafe error code" }
            return SafeErrorCode(code)
        }

        fun fromReasonCode(reasonCode: String?): SafeErrorCode =
            reasonCode
                ?.takeIf { it.matches(SafeCodeRegex) }
                ?.let(::SafeErrorCode)
                ?: UNKNOWN
    }
}
