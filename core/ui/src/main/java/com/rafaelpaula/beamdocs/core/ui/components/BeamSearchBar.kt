package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BeamSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    height: Dp = BeamUi.inputHeight,
    cornerRadius: Dp = BeamRadius.pill,
    iconSize: Dp = BeamUi.iconLg,
    textStyle: TextStyle = BeamType.cardTitle,
    borderColor: Color? = null
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }
    val shape = RoundedCornerShape(cornerRadius)
    val containerColor by animateColorAsState(
        targetValue = if (isPressed) stateLayer.pressedContainer else palette.surfaceMuted,
        animationSpec = BeamMotion.fast(),
        label = "beam_search_container"
    )
    val outlineColor by animateColorAsState(
        targetValue = when {
            isPressed -> stateLayer.focusedBorder
            borderColor != null -> borderColor
            else -> palette.borderSoft
        },
        animationSpec = BeamMotion.fast(),
        label = "beam_search_border"
    )
    
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(containerColor)
            .border(BeamUi.borderHairline, outlineColor, shape)
            .then(clickableModifier)
            .padding(horizontal = BeamUi.space16),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(iconSize)
        )
        Spacer(modifier = Modifier.width(BeamUi.space12))
        
        Text(
            text = query.ifEmpty { placeholder },
            modifier = Modifier.weight(1f),
            style = textStyle,
            color = if (query.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (trailingAction != null) {
            Spacer(modifier = Modifier.width(BeamUi.space12))
            trailingAction()
        }
    }
}
