package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * BeamPrimaryFab — "Floating Capsule" FAB z animowanym collapse/expand.
 *
 * @param expanded  true = kapsułka z tekstem, false = okrągła ikona (przy scrollowaniu).
 * @param visible   false = FAB chowa się (przy selekcji wielu elementów).
 */
@Composable
fun BeamPrimaryFab(
    onClick: () -> Unit,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
    visible: Boolean = true
) {
    val palette = BeamColors.current
    // Animacja widoczności całego FAB
    // Animacja radiusu — kapsułka vs. kółko
    val cornerRadius by animateDpAsState(
        targetValue = BeamRadius.pill,
        animationSpec = BeamMotion.springSnappy(),
        label = "fab_corner"
    )

    // Kolor tła (można rozszerzyć np. dla trybu selekcji)
    val containerColor by animateColorAsState(
        targetValue = palette.fabContainer,
        animationSpec = BeamMotion.standard(),
        label = "fab_color"
    )
    val contentColor by animateColorAsState(
        targetValue = palette.fabContent,
        animationSpec = BeamMotion.standard(),
        label = "fab_content_color"
    )

    if (!visible) return

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(BeamUi.inputHeight)
            .defaultMinSize(minWidth = BeamUi.inputHeight)
            .widthIn(max = BeamUi.fabMaxWidth)
            .semantics {
                contentDescription = text
                role = Role.Button
            },
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = BeamUi.fabElevation,
        tonalElevation = BeamElevation.none
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (expanded) BeamUi.space24 else BeamUi.space16,
                vertical = BeamUi.space16
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconLg)
            )
            // Animowany tekst — fade + slide in/out
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(BeamMotion.standard()) + expandHorizontally(BeamMotion.springSnappy()),
                exit = fadeOut(BeamMotion.fast()) + shrinkHorizontally(BeamMotion.fast())
            ) {
                Row {
                    Spacer(Modifier.width(BeamUi.space12))
                    Text(
                        text = text,
                        style = BeamType.buttonLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
