package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Whether a page's loading placeholder may show: only once [delayMillis] has passed, so a fast read
 * replaces a blank page directly and nothing appears only to disappear.
 *
 * [leaving] is true while the result already replaces the page. The decision is taken in
 * composition, in the frame that also composes the result, so a result that lands as the delay runs
 * out is never preceded by a placeholder; a placeholder already shown stays while the page fades out.
 */
@Composable
internal fun rememberDelayedLoadingPlaceholder(delayMillis: Long, leaving: Boolean): Boolean {
    var delayElapsed by remember { mutableStateOf(false) }
    var placeholderShown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(delayMillis)
        delayElapsed = true
    }
    val showPlaceholder = placeholderShown || (delayElapsed && !leaving)
    if (showPlaceholder && !placeholderShown) SideEffect { placeholderShown = true }
    return showPlaceholder
}
