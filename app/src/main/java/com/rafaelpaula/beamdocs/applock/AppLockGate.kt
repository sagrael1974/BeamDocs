package com.rafaelpaula.beamdocs.applock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

/**
 * Covers the app while it is locked. [mode] picks the body and the one button: unlock with the
 * device lock, or set a device lock when there is none. The setup button stays enabled, so a setup
 * screen that did not open can be tried again. In a window too low for the content the content
 * scrolls, so the button can always be reached.
 */
@Composable
fun AppLockGate(
    isLocked: Boolean,
    mode: AppLockGateMode,
    authenticationPromptPending: Boolean,
    onUnlockClick: () -> Unit,
    onSetDeviceLockClick: () -> Unit
) {
    if (!isLocked) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .background(MaterialTheme.colorScheme.background)
            .padding(BeamUi.space24),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Icon(
                imageVector = BeamIcons.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.app_lock_locked_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                // The gate paints its background with a draw modifier and sits
                // outside any Surface, so nothing provides a content color and
                // LocalContentColor stays at its Material 3 default of black.
                // Every other element here names its own color; this one must
                // too, or the title is black on the dark background.
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    when (mode) {
                        AppLockGateMode.Unlock -> R.string.app_lock_locked_body
                        AppLockGateMode.DeviceLockRequired -> R.string.app_lock_device_lock_required
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            when (mode) {
                AppLockGateMode.Unlock -> Button(
                    enabled = !authenticationPromptPending,
                    onClick = onUnlockClick
                ) {
                    Text(stringResource(R.string.app_lock_unlock_action))
                }
                AppLockGateMode.DeviceLockRequired -> Button(onClick = onSetDeviceLockClick) {
                    Text(stringResource(R.string.app_lock_set_device_lock_action))
                }
            }
        }
    }
}
