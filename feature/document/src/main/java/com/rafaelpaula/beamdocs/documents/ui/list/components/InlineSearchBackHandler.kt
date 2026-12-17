package com.rafaelpaula.beamdocs.documents.ui.list.components

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** What one system Back (or one ESC) does to an open search. */
internal enum class InlineSearchBackStep { HideKeyboard, Close, PassThrough }

/**
 * The one Back rule of a search (supersedes the focus-release rule of 2026-09-16; Rafael,
 * 2026-12-17): a visible keyboard hides and the search stays open with its query and field focus;
 * an open search without a keyboard closes and clears its query; a closed search lets Back through.
 *
 * The keyboard is an input because the IME does not always take Back first: a handler re-enabled
 * while the keyboard is up (a selection just cleared, M5) receives the press itself. Selection,
 * dialogs, sheets and menus keep their own handlers, registered after or above this one.
 */
internal fun inlineSearchBackStep(
    keyboardVisible: Boolean,
    open: Boolean
): InlineSearchBackStep = when {
    !open -> InlineSearchBackStep.PassThrough
    keyboardVisible -> InlineSearchBackStep.HideKeyboard
    else -> InlineSearchBackStep.Close
}

/**
 * Registers [inlineSearchBackStep] as one handler. The keyboard is read from the window's own
 * insets at the moment of the press, not from composition: a value captured when the handler was
 * registered would be one press late, and the overlay's `imePadding` consumes the inset for its
 * children only, never for the window. [onClose] is the same close the arrow and ESC run.
 */
@Composable
internal fun InlineSearchBackHandler(
    enabled: Boolean,
    open: Boolean,
    onClose: () -> Unit
) {
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler(enabled = enabled && open) {
        when (inlineSearchBackStep(keyboardVisible = view.isImeVisible(), open = open)) {
            // Hiding keeps the field focused, so the next press closes rather than releases focus.
            InlineSearchBackStep.HideKeyboard -> keyboard?.hide()
            InlineSearchBackStep.Close -> onClose()
            InlineSearchBackStep.PassThrough -> Unit
        }
    }
}

private fun View.isImeVisible(): Boolean =
    ViewCompat.getRootWindowInsets(this)?.isVisible(WindowInsetsCompat.Type.ime()) == true

/**
 * ESC while a search is open is one Back: the key-down with no repeat runs [onEscape], which hands
 * one press to the activity's Back dispatcher, so selection, the keyboard rule and the close run in the same order
 * as for Back. Every ESC event is consumed while [isSearchOpen], so the platform never also turns
 * it into a fallback Back (one key, one step); repeats and the key-up add nothing. With Search
 * closed the key passes untouched. Dialogs, sheets and menus are windows of their own and see the
 * key first.
 */
internal fun Modifier.searchEscapeKey(isSearchOpen: () -> Boolean, onEscape: () -> Unit): Modifier =
    onPreviewKeyEvent { event ->
        if (event.key != Key.Escape || !isSearchOpen()) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onEscape()
        true
    }
