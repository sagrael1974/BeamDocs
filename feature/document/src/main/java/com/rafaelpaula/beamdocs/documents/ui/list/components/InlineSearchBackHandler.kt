package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalFocusManager

/** What one system Back does to an inline search field. */
internal enum class InlineSearchBackStep { ReleaseFocus, Close, PassThrough }

/**
 * The one Back rule of an inline search field: a focused field gives up focus and
 * keeps its query; an unfocused field that is still open closes and clears it.
 *
 * The soft keyboard is not part of the rule. While it is visible the IME consumes
 * Back before any handler sees it, so the number of presses a user needs depends
 * on the keyboard and is not something this function decides.
 */
internal fun inlineSearchBackStep(
    focused: Boolean,
    expanded: Boolean,
    query: String
): InlineSearchBackStep = when {
    focused -> InlineSearchBackStep.ReleaseFocus
    expanded || query.isNotBlank() -> InlineSearchBackStep.Close
    else -> InlineSearchBackStep.PassThrough
}

/** Registers [inlineSearchBackStep] as one handler; [onClose] is the same close the arrow runs. */
@Composable
internal fun InlineSearchBackHandler(
    enabled: Boolean,
    focused: Boolean,
    expanded: Boolean,
    query: String,
    onClose: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val step = inlineSearchBackStep(focused = focused, expanded = expanded, query = query)
    BackHandler(enabled = enabled && step != InlineSearchBackStep.PassThrough) {
        when (step) {
            InlineSearchBackStep.ReleaseFocus -> focusManager.clearFocus()
            InlineSearchBackStep.Close -> onClose()
            InlineSearchBackStep.PassThrough -> Unit
        }
    }
}
