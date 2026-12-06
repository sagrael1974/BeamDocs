package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController

/**
 * Whether [backStackEntry] is the committed current entry of the back stack, matched by entry
 * identity: the documents route's `DocumentsRouteChrome.isCurrentBackStackEntry`. Back pops the
 * entry above at once; a predictive Back gesture pops it only on commit, so neither its progress nor
 * its cancel changes this value. Read from the back stack itself, not from NavHost's transition.
 */
@Composable
internal fun NavController.isCurrentBackStackEntry(backStackEntry: NavBackStackEntry): Boolean {
    val backStack by currentBackStack.collectAsState()
    return backStack.lastOrNull()?.id == backStackEntry.id
}
