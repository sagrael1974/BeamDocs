package com.rafaelpaula.beamdocs.backup.domain

class WipeablePassword private constructor(
    private val chars: CharArray
) : AutoCloseable {
    private var closed: Boolean = false

    fun useCopy(): CharArray {
        check(!closed) { "password_closed" }
        return chars.copyOf()
    }

    fun isWiped(): Boolean = chars.all { it == '\u0000' }

    override fun close() {
        chars.fill('\u0000')
        closed = true
    }

    companion object {
        fun from(chars: CharArray): WipeablePassword =
            WipeablePassword(chars.copyOf())
    }
}
