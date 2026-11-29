package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.LocalBeamDesign
import com.rafaelpaula.beamdocs.core.ui.theme.beamSnackbarColors

/**
 * The one snackbar in BeamDocs.
 *
 * Material's default snackbar is an inverse surface - a dark slab in the light
 * theme and a pale one in the dark theme - which made a routine "saved" land
 * louder than anything else on screen. This host keeps Material's mechanics
 * untouched: queueing, duration, the action and dismiss results and the
 * accessibility live region all come from `SnackbarHost` and `Snackbar`. Only
 * the appearance moves onto the floating surface menus and dialogs already use
 * under Quiet Professional, or onto the `snackbar-*` roles of Redesign B
 * (`docs/design.md` -> Redesign B, D4a); `beamSnackbarColors` picks the four colours.
 *
 * Swipe is the one mechanic Material does not bring. `SnackbarHost` exposes a
 * dismiss action to TalkBack and nothing to a finger, so a confirmation sits
 * over the bottom of the screen - and over whatever it covers there - for its
 * full duration. Swiping the snackbar to either side settles it off screen and
 * then calls [androidx.compose.material3.SnackbarData.dismiss], the same result
 * a timeout produces: no message in BeamDocs carries an undo, so nothing is
 * lost by getting rid of it early. The state is keyed on the snackbar data, not
 * saved, so a swiped-away message cannot hand its dismissed state to the next
 * one.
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
    val colors = beamSnackbarColors(LocalBeamDesign.current, palette.isDark, palette)
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        val swipeState = remember(data) {
            SwipeToDismissBoxState(
                initialValue = SwipeToDismissBoxValue.Settled,
                positionalThreshold = positionalThreshold
            )
        }
        SwipeToDismissBox(
            state = swipeState,
            backgroundContent = {},
            onDismiss = { data.dismiss() }
        ) {
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(BeamRadius.lg),
                containerColor = colors.container,
                contentColor = colors.message,
                actionColor = colors.action,
                actionContentColor = colors.action,
                dismissActionContentColor = colors.dismiss
            )
        }
    }
}
