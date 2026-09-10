package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface

/**
 * The one snackbar in BeamDocs.
 *
 * Material's default snackbar is an inverse surface - a dark slab in the light
 * theme and a pale one in the dark theme - which made a routine "saved" land
 * louder than anything else on screen. This host keeps Material's mechanics
 * untouched: queueing, duration, the action and dismiss results, swipe and the
 * accessibility live region all come from `SnackbarHost` and `Snackbar`. Only
 * the appearance moves onto the floating surface menus and dialogs already use.
 *
 * A success and a failure look the same here; the message itself says which it
 * is. Where a host sits - above a sticky bar, a dock or the navigation - stays
 * with the caller's [modifier].
 */
@Composable
fun BeamSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(BeamRadius.lg),
            containerColor = BeamSurface.surfaceFloating,
            contentColor = palette.text,
            actionColor = palette.primary,
            actionContentColor = palette.primary,
            dismissActionContentColor = palette.textSub
        )
    }
}
