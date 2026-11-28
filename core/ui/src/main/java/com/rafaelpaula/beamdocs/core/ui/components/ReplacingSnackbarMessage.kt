package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shows a message on [snackbarHostState]. A new message replaces the one still showing instead of
 * queueing behind it: cancelling `showSnackbar` dismisses its snackbar, so repeated taps on a picker
 * that cannot start never build a backlog.
 *
 * Each call cancels only this helper's own previous message: it dismisses that snackbar if it is
 * showing, or drops it while it still waits behind another message. Messages that other producers
 * show on the same host are untouched. Leaving composition cancels a message that is still pending.
 */
@Composable
fun rememberReplacingSnackbarMessage(snackbarHostState: SnackbarHostState): (String) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(snackbarHostState, scope) {
        var current: Job? = null
        { message: String ->
            current?.cancel()
            current = scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }
}
