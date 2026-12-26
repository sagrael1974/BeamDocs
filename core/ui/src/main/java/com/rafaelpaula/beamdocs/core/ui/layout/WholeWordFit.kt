package com.rafaelpaula.beamdocs.core.ui.layout

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

// The one rule that keeps the words of a large text whole (Rafael 2026-12-10, the folder name; since
// 2026-12-22 also the Settings subpage bar), and the one measure of a text's widest word.

/**
 * The index of the first of [roles], ordered largest first, in which every whitespace-separated word
 * of [text] fits on one line of [availableWidth] px, so no line breaks inside a word; the last index
 * when a word is too wide for all of them, and only then may it break.
 */
fun TextMeasurer.wholeWordRoleIndex(text: String, roles: List<TextStyle>, availableWidth: Int): Int {
    val words = wordsOf(text)
    return wholeWordRoleIndex(roles.size, availableWidth) { role ->
        widestWordWidth(this, words, roles[role])
    }
}

/** The width in px of the widest word of [text], the least a wrapped text needs to keep its words whole. */
fun TextMeasurer.widestWordWidth(text: String, style: TextStyle): Int = widestWordWidth(this, wordsOf(text), style)

/** The width of [text] on one line. */
fun TextMeasurer.singleLineWidth(text: String, style: TextStyle, density: Density): Dp =
    with(density) { measure(text, style, softWrap = false).size.width.toDp() }

/**
 * The index of the first of [candidateCount] roles whose widest word, as [widestWordWidth] reports
 * it, is at most [availableWidth]; the last index when the word fits in none.
 */
internal fun wholeWordRoleIndex(
    candidateCount: Int,
    availableWidth: Int,
    widestWordWidth: (role: Int) -> Int
): Int {
    require(candidateCount > 0) { "no candidate role" }
    return (0 until candidateCount).firstOrNull { widestWordWidth(it) <= availableWidth } ?: (candidateCount - 1)
}

/** The words of [text], split on whitespace. */
internal fun wordsOf(text: String): List<String> = text.split(WHITESPACE).filter { it.isNotEmpty() }

private fun widestWordWidth(measurer: TextMeasurer, words: List<String>, style: TextStyle): Int =
    words.maxOfOrNull { word -> measurer.measure(word, style, softWrap = false, maxLines = 1).size.width } ?: 0

private val WHITESPACE = Regex("\\s+")
