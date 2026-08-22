package com.rafaelpaula.beamdocs.settings.ui.welcome

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The single action of the welcome screen. [onContinue] leaves the screen and on first run also
 * persists that the user saw it, so the bar owns the once-only guard: it survives recreation and
 * shows the pending state instead of letting a second tap through.
 */
@Composable
internal fun WelcomeContinueBar(
    label: String,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BeamColors.current
    var isContinuing by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background
    ) {
        Button(
            onClick = {
                if (!isContinuing) {
                    isContinuing = true
                    onContinue()
                }
            },
            enabled = !isContinuing,
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space20)
                .heightIn(min = BeamUi.buttonHeight),
            shape = RoundedCornerShape(BeamRadius.lg),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                disabledContainerColor = colors.surfaceVar,
                disabledContentColor = colors.textMuted
            )
        ) {
            if (isContinuing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(BeamUi.iconMd),
                    strokeWidth = 2.dp,
                    color = colors.textMuted
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}
