package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BeamAdaptiveContent(
    modifier: Modifier = Modifier,
    content: @Composable (BeamUi.LayoutMetrics) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val metrics = BeamUi.layoutFor(
            width = maxWidth,
            height = maxHeight,
            fontScale = LocalDensity.current.fontScale
        )
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = metrics.contentMaxWidth)
                    .fillMaxSize()
            ) {
                content(metrics)
            }
        }
    }
}
