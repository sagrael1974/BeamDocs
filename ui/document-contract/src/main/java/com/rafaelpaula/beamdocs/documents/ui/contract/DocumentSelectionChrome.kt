package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Immutable

/**
 * Contextual selection actions published by a document route to the app shell.
 *
 * The shell owns placement; the route owns the currently selected documents and
 * the action callbacks. Selection state therefore stays scoped to the route's
 * own state holder, and this contract is the only thing the shell needs to know
 * about it.
 */
@Immutable
data class DocumentSelectionChrome(
    val selectedCount: Int,
    val onClear: () -> Unit,
    val onMove: () -> Unit,
    val onShare: () -> Unit,
    val onDelete: () -> Unit
)

/** Stable identity of the [androidx.navigation.NavBackStackEntry] that owns chrome. */
@JvmInline
value class ChromeOwnerId(val value: String)
