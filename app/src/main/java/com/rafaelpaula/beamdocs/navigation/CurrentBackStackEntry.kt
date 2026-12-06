package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController

/**
 * Whether the entry [entryId] is the committed current entry of this back stack, by entry
 * identity. Back pops the entry above at once; a predictive Back gesture pops it only on commit,
 * so neither its progress nor its cancel changes the answer. The one rule behind "Detail leaves
 * once" and "Detail takes no input while not current" (BeamDocs_App_Flow.md -> Document Detail).
 */
internal fun NavController.isCurrentEntry(entryId: String): Boolean =
    currentBackStackEntry?.id == entryId

/**
 * [entry]'s [isCurrentEntry] as a stable lambda for composition. It starts from the synchronous
 * answer, so an entry is current from its first composed frame, and follows
 * `currentBackStackEntryFlow`, so a pop or a cover above it shows from the next frame on. Read it
 * only where the answer is used: the destination that produces it does not recompose on a change.
 */
@Composable
internal fun NavController.rememberEntryTakesInput(entry: NavBackStackEntry): () -> Boolean {
    val isCurrent = remember(this, entry) { mutableStateOf(isCurrentEntry(entry.id)) }
    LaunchedEffect(this, entry) {
        currentBackStackEntryFlow.collect { isCurrent.value = isCurrentEntry(entry.id) }
    }
    return remember(isCurrent) { { isCurrent.value } }
}
