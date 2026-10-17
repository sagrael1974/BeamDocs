package com.rafaelpaula.beamdocs.signatures.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextStampSpecTest {

    @Test
    fun `pasted line breaks become single spaces`() {
        assertEquals("Warszawa 12 maja", TextStampSpec.normalize("Warszawa\r\n12\nmaja"))
        assertEquals("a b", TextStampSpec.normalize("a\rb"))
    }

    @Test
    fun `only the ends are trimmed and inner spaces stay`() {
        assertEquals("Jan  Kowalski", TextStampSpec.normalize("  Jan  Kowalski \n"))
    }

    @Test
    fun `whitespace only is not placeable`() {
        assertEquals("", TextStampSpec.normalize(" \r\n\t "))
        assertFalse(TextStampSpec.isPlaceable(""))
        assertFalse(TextStampSpec.isPlaceable("   "))
    }

    @Test
    fun `eighty code points pass unchanged`() {
        val text = "ż".repeat(TextStampSpec.MAX_CODE_POINTS)

        assertEquals(text, TextStampSpec.normalize(text))
        assertTrue(TextStampSpec.isPlaceable(text))
    }

    @Test
    fun `the limit counts code points so an emoji is one and is never split`() {
        val emoji = "😀"
        val text = "a".repeat(TextStampSpec.MAX_CODE_POINTS - 1) + emoji + "b"

        val normalized = TextStampSpec.normalize(text)

        assertEquals("a".repeat(TextStampSpec.MAX_CODE_POINTS - 1) + emoji, normalized)
        assertEquals(TextStampSpec.MAX_CODE_POINTS, normalized.codePointCount(0, normalized.length))
        assertFalse(TextStampSpec.isPlaceable(text))
    }

    @Test
    fun `a combining mark is its own code point`() {
        // "e" + COMBINING ACUTE ACCENT is two code points, so forty of them fill the limit.
        val decomposed = "é".repeat(TextStampSpec.MAX_CODE_POINTS / 2)

        assertEquals(decomposed, TextStampSpec.normalize(decomposed))
        assertEquals(decomposed, TextStampSpec.normalize(decomposed + "é"))
    }

    @Test
    fun `a cut never leaves a trailing space`() {
        val text = "a".repeat(TextStampSpec.MAX_CODE_POINTS - 1) + " b"

        assertEquals("a".repeat(TextStampSpec.MAX_CODE_POINTS - 1), TextStampSpec.normalize(text))
    }

    @Test
    fun `text the dialog could not produce is not placeable`() {
        assertFalse(TextStampSpec.isPlaceable(" lead"))
        assertFalse(TextStampSpec.isPlaceable("two\nlines"))
        assertTrue(TextStampSpec.isPlaceable(TextStampSpec.CHECK_MARK))
    }

    @Test
    fun `the typing cap keeps spaces and stops at the limit without splitting a pair`() {
        assertEquals("Jan ", TextStampSpec.capLength("Jan "))
        val emoji = "😀"
        val capped = TextStampSpec.capLength("a".repeat(TextStampSpec.MAX_CODE_POINTS - 1) + emoji + emoji)
        assertEquals(TextStampSpec.MAX_CODE_POINTS, capped.codePointCount(0, capped.length))
        assertTrue(capped.endsWith(emoji))
    }
}
