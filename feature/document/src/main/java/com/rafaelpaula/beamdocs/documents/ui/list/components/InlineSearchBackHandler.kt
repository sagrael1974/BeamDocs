package com.rafaelpaula.beamdocs.documents.ui.list.components

import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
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

/** What one system Back (or one ESC) does to an open search or a selection. */
internal enum class InlineSearchBackStep { HideKeyboard, ClearSelection, Close, PassThrough }

/**
 * The one Back rule of a search (supersedes the focus-release rule of 2026-09-16 and "selection
 * before keyboard"; Rafael, 2026-12-17, "Klawiatura wszędzie"): while a search is open a visible
 * keyboard hides first and the search, its query, field focus and any selection stay; then a
 * selection clears and the search stays; then the open search closes and clears its query. With no
 * search open a selection clears as before and anything else lets Back through.
 *
 * The keyboard is an input because the IME does not always take Back first: a handler enabled
 * while the keyboard is up (Start's selection, M5) receives the press itself. Dialogs, sheets and
 * menus keep their own handlers, registered above this one.
 */
internal fun inlineSearchBackStep(
    keyboardVisible: Boolean,
    selected: Boolean,
    open: Boolean
): InlineSearchBackStep = when {
    open && keyboardVisible -> InlineSearchBackStep.HideKeyboard
    selected -> InlineSearchBackStep.ClearSelection
    open -> InlineSearchBackStep.Close
    else -> InlineSearchBackStep.PassThrough
}

/**
 * Registers [inlineSearchBackStep] as one handler. The keyboard is read from the window's own
 * insets at the moment of the press, not from composition: a value captured when the handler was
 * registered would be one press late, and the overlay's `imePadding` consumes the inset for its
 * children only, never for the window. [onClose] is the same close the arrow and ESC run;
 * [onClearSelection] is the selection's own clear (a search handler passes `selected = false`).
 */
@Composable
internal fun InlineSearchBackHandler(
    enabled: Boolean,
    open: Boolean,
    onClose: () -> Unit,
    selected: Boolean = false,
    onClearSelection: () -> Unit = {}
) {
    val view = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    val hide = remember { KeyboardHideRequest() }
    DisposableEffect(view) {
        // The window's insets still show the keyboard until the IME has gone; a second press in that
        // time must not hide it again. The request ends at the first layout without the keyboard.
        val listener = ViewTreeObserver.OnGlobalLayoutListener { if (!view.isImeVisible()) hide.pending = false }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose { view.viewTreeObserver.removeOnGlobalLayoutListener(listener) }
    }
    BackHandler(enabled = enabled && (open || selected)) {
        val keyboardVisible = view.isImeVisible() && !hide.pending
        when (inlineSearchBackStep(keyboardVisible = keyboardVisible, selected = selected, open = open)) {
            // Hiding keeps the field focused, so the next press clears or closes, never releases focus.
            InlineSearchBackStep.HideKeyboard -> {
                hide.pending = true
                keyboard?.hide()
            }
            InlineSearchBackStep.ClearSelection -> onClearSelection()
            InlineSearchBackStep.Close -> onClose()
            InlineSearchBackStep.PassThrough -> Unit
        }
    }
}

/** A hide this handler asked for that the window's insets do not show yet. */
private class KeyboardHideRequest {
    var pending = false
}

private fun View.isImeVisible(): Boolean =
    ViewCompat.getRootWindowInsets(this)?.isVisible(WindowInsetsCompat.Type.ime()) == true

/**
 * ESC while a search is open is one Back: the key-down with no repeat runs [onEscape], which hands
 * one press to the activity's Back dispatcher, so the keyboard, the selection and the close run in
 * the same order as for Back. Every ESC event is consumed while [isSearchOpen], so the platform never also turns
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
