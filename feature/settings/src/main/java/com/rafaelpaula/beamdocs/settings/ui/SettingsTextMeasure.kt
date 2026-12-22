package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.layout.widestWordWidth

// Text widths for the "does it fit" rules of Settings, in the shown language and font scale.

/** The width of [text] on one line. */
internal fun TextMeasurer.singleLineWidth(text: String, style: TextStyle, density: Density): Dp =
    with(density) { measure(text, style, softWrap = false).size.width.toDp() }

/** The width of the longest word of [text], the least a wrapped text needs to keep its words whole. */
internal fun TextMeasurer.longestWordWidth(text: String, style: TextStyle, density: Density): Dp =
    with(density) { widestWordWidth(text, style).toDp() }

/** How many lines [text] takes when it wraps in [width]. */
internal fun TextMeasurer.wrappedLineCount(text: String, style: TextStyle, width: Dp, density: Density): Int =
    with(density) { measure(text, style, constraints = Constraints(maxWidth = width.toPx().toInt())).lineCount }
