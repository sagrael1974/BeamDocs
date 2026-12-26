package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The one surface of everything the editor says under the page: the placement hint, the text field, the
 * keep-signature opt-in, the limit note and the unavailable card. `surface`, lifted off the screen like
 * Detail's OCR row, which stands in the same slot while reading.
 */
@Composable
internal fun Modifier.signingCard(): Modifier =
    shadow(BeamUi.fabElevation, SigningCardShape, clip = false)
        .background(BeamColors.current.surface, SigningCardShape)

/** A pill at one line's height; fixed, so the corners of a taller card at 200% stay clear of its text. */
internal val SigningCardShape = RoundedCornerShape(BeamRadius.sheet)
