package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow

/**
 * The hero's folder name (S3-B3c, Rafael 2026-12-10): drawn in the largest of [folderHeroNameRoles]
 * in which every whitespace-separated word fits on one line of the name column, so no line breaks
 * inside a word. Only a word too wide even for the last role may break. At most three lines, then
 * an ellipsis; one text node with the full name in semantics.
 */
@Composable
internal fun FolderHeroName(name: String, color: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val roles = folderHeroNameRoles(MaterialTheme.typography)
        val measurer = rememberTextMeasurer()
        val available = constraints.maxWidth
        val index = remember(name, roles, available, measurer) {
            val words = folderHeroNameWords(name)
            folderHeroNameRoleIndex(roles.size, available) { role ->
                widestWordWidth(measurer, words, roles[role])
            }
        }
        Text(
            text = name,
            style = roles[index],
            color = color,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .semantics { heading() }
                .testTag(FolderInteriorTestTags.HeroName)
        )
    }
}

/**
 * Existing roles of the theme, largest first: today's hero role (`displayMedium`, 34 / 40 in
 * Redesign B) and the next smaller display and headline roles down to `titleLarge`.
 */
internal fun folderHeroNameRoles(typography: Typography): List<TextStyle> = listOf(
    typography.displayMedium,
    typography.displaySmall,
    typography.headlineLarge,
    typography.headlineMedium,
    typography.headlineSmall,
    typography.titleLarge
)

/**
 * The index of the first of [candidateCount] roles whose widest word, as [widestWordWidth] reports
 * it, is at most [availableWidth]; the last index when the word fits in none.
 */
internal fun folderHeroNameRoleIndex(
    candidateCount: Int,
    availableWidth: Int,
    widestWordWidth: (role: Int) -> Int
): Int {
    require(candidateCount > 0) { "no candidate role" }
    return (0 until candidateCount).firstOrNull { widestWordWidth(it) <= availableWidth } ?: (candidateCount - 1)
}

/** The name's words, split on whitespace. */
internal fun folderHeroNameWords(name: String): List<String> = name.split(WHITESPACE).filter { it.isNotEmpty() }

private fun widestWordWidth(measurer: TextMeasurer, words: List<String>, style: TextStyle): Int =
    words.maxOfOrNull { word -> measurer.measure(word, style, softWrap = false, maxLines = 1).size.width } ?: 0

private val WHITESPACE = Regex("\\s+")
