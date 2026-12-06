package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsCurrentEntry
import kotlinx.coroutines.flow.map

/**
 * [backStackEntry] as the documents route's `DocumentsRouteChrome.currentEntry`: the committed
 * current entry of the back stack, matched by entry identity. Back pops the entry above at once; a
 * predictive Back gesture pops it only on commit, so neither its progress nor its cancel changes it.
 * Public navigation API only: the current entry is read from the back stack when asked, and its flow
 * only says when to ask again. Not NavHost's transition.
 */
@Composable
internal fun NavController.documentsCurrentEntry(backStackEntry: NavBackStackEntry): DocumentsCurrentEntry =
    remember(this, backStackEntry) {
        DocumentsCurrentEntry(
            changes = currentBackStackEntryFlow.map { },
            isCurrent = { currentBackStackEntry?.id == backStackEntry.id }
        )
    }
