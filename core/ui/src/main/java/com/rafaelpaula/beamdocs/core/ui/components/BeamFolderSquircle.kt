package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderIconShape
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone

/**
 * The folder squircle (S3-B3a2): the folder icon shape of [size] filled with [tone]'s content colour,
 * [glyph] centred at [glyphSize] in [tone]'s container colour. Decorative: it has no semantics of
 * its own, the tile or hero around it names the folder. Sizes come from the caller (tile 36 / 18,
 * hero 64 / 32 in `docs/design.md` -> Redesign B).
 */
@Composable
fun BeamFolderSquircle(
    tone: BeamFolderTone,
    glyph: ImageVector,
    size: Dp,
    glyphSize: Dp,
    modifier: Modifier = Modifier
) {
    FolderShape(fill = tone.content, ink = tone.container, glyph = glyph, size = size, glyphSize = glyphSize, modifier = modifier)
}

/**
 * The squircle with its two colours swapped (`arkusze-b`, board B-Przenies): [tone]'s container colour as
 * the fill and its content colour as the ink. For a sheet's folder rows, whose own background is the
 * sheet and not the folder's colour. Decorative too.
 */
@Composable
fun BeamFolderTile(
    tone: BeamFolderTone,
    glyph: ImageVector,
    size: Dp,
    glyphSize: Dp,
    modifier: Modifier = Modifier
) {
    FolderShape(fill = tone.container, ink = tone.content, glyph = glyph, size = size, glyphSize = glyphSize, modifier = modifier)
}

@Composable
private fun FolderShape(fill: Color, ink: Color, glyph: ImageVector, size: Dp, glyphSize: Dp, modifier: Modifier) {
    Box(
        modifier = modifier.size(size).background(fill, BeamFolderIconShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(glyphSize)
        )
    }
}
