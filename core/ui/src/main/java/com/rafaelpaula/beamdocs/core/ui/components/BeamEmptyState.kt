package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BeamEmptyState(
    image: Painter,
    title: String,
    body: String? = null,
    modifier: Modifier = Modifier,
    primaryAction: (@Composable () -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(BeamUi.space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = image,
            contentDescription = null,
            modifier = Modifier.size(120.dp) // standard empty state size
        )
        Spacer(modifier = Modifier.height(BeamUi.space24))
        Text(
            text = title,
            style = BeamType.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (!body.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(BeamUi.space8))
            Text(
                text = body,
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        
        if (primaryAction != null) {
            Spacer(modifier = Modifier.height(BeamUi.space32))
            primaryAction()
        }
        
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            Spacer(modifier = Modifier.height(BeamUi.space16))
            TextButton(
                onClick = onSecondaryAction,
                modifier = Modifier.height(BeamUi.minTouchTarget)
            ) {
                Text(
                    text = secondaryActionLabel,
                    style = BeamType.buttonLabel,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
