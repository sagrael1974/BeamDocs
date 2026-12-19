package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager

/** Why a search closes: the user left it (arrow, Back, ESC), or a folder hit navigates on from it. */
internal enum class SearchClose { Return, Navigation }

/**
 * The hand-back of focus from a closed search to the control that opened it (Rafael, 2026-12-17).
 * Each close of a screen's searches reports here; a [SearchClose.Return] leaves one pending return,
 * a navigation drops it. The opener that is on screen consumes it: in keyboard mode it takes focus,
 * after a touch close nothing is focused, as before. The return ends with the close it belongs to:
 * [SearchFocusReturnExpiry] drops it when no opener took it within the frames after the close
 * (opener gone: a folder became empty), and every open drops it, so a later opener never takes
 * focus from an old close.
 */
@Stable
internal class SearchFocusReturn {
    var pending by mutableStateOf(false)
        private set

    fun onClosed(close: SearchClose) {
        pending = close == SearchClose.Return
    }

    fun onOpened() {
        pending = false
    }

    fun consume() {
        pending = false
    }
}

/**
 * A [FocusRequester] for a search opener; attach it to the opener (or a parent whose first
 * focusable child is the opener). The pending return is observed inside one effect keyed only on
 * [focusReturn], so consuming it cannot cancel the request that follows. The request waits one
 * frame, so the closing field has left focus and the opener, composed in this same scope, is
 * attached and focusable.
 */
@Composable
internal fun rememberSearchOpenerFocusRequester(focusReturn: SearchFocusReturn): FocusRequester {
    val requester = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    LaunchedEffect(focusReturn) {
        snapshotFlow { focusReturn.pending }.collect { pending ->
            if (!pending) return@collect
            focusReturn.consume()
            if (inputModeManager.inputMode != InputMode.Keyboard) return@collect
            withFrameNanos { }
            requester.requestFocus()
        }
    }
    return requester
}

/**
 * Ends a pending return with the close it belongs to: an opener composed with the close consumes
 * it in the first frame after it; whatever is still pending [FRAMES_TO_CONSUME] frames later had
 * no opener and is dropped. Call once per owner of a [SearchFocusReturn].
 */
@Composable
internal fun SearchFocusReturnExpiry(focusReturn: SearchFocusReturn) {
    LaunchedEffect(focusReturn) {
        snapshotFlow { focusReturn.pending }.collect { pending ->
            if (!pending) return@collect
            repeat(FRAMES_TO_CONSUME) { withFrameNanos { } }
            focusReturn.consume()
        }
    }
}

private const val FRAMES_TO_CONSUME = 3
