package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType

/**
 * A quieter heading for groups inside a screen section.
 *
 * Layout-owned spacing and touch targets stay with the caller so the component
 * can be used by settings, reminders and folder subsections without changing
 * their existing row rhythm.
 */
@Composable
fun BeamSubsectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    titleColor: Color = BeamColors.current.textSub,
    titleFontWeight: FontWeight? = null
) {
    Text(
        text = title,
        modifier = modifier,
        style = BeamType.subsectionHeader,
        fontWeight = titleFontWeight,
        color = titleColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
