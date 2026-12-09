package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    Box(
        modifier = modifier.size(size).background(tone.content, BeamFolderIconShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = null,
            tint = tone.container,
            modifier = Modifier.size(glyphSize)
        )
    }
}
