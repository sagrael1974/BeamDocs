package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BeamSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val shouldStack = actionText != null && policy.useLargeTextRows

        if (shouldStack) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                BeamSectionTitle(title = title, maxLines = policy.titleMaxLines)
                BeamSectionAction(actionText = actionText, onActionClick = onActionClick)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BeamSectionTitle(
                    title = title,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                BeamSectionAction(actionText = actionText, onActionClick = onActionClick)
            }
        }
    }
}

@Composable
private fun BeamSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    maxLines: Int
) {
    Text(
        text = title,
        modifier = modifier,
        style = BeamType.sectionTitle,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = maxLines,
        overflow = TextOverflow.Clip
    )
}

@Composable
private fun BeamSectionAction(
    actionText: String?,
    onActionClick: (() -> Unit)?
) {
    if (actionText == null || onActionClick == null) return
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = BeamUi.minTouchTarget, minWidth = BeamUi.minTouchTarget)
            .clickable { onActionClick() }
            .padding(horizontal = BeamUi.space8),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = actionText,
            style = BeamType.buttonLabel,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
            overflow = TextOverflow.Clip
        )
    }
}
