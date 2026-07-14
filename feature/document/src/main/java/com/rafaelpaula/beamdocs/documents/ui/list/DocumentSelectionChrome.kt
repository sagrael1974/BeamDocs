package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Immutable

/**
 * Contextual selection actions published by a document route to the app shell.
 *
 * The shell owns placement; the route owns the currently selected documents and
 * the action callbacks. This keeps selection state scoped to [DocumentsViewModel]
 * while allowing the shell to swap its chrome in a later slice.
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
