package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.security.AppLockUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The one tab switch ([switchShellTab], behind [navigateToShellDestination]) on a real navigation
 * host with the shell's routes: Start stays at the bottom of the back stack, each tab restores its
 * own saved stack (a nested list opened from Terminy comes back with it), the Start tile `Terminy`
 * makes the same switch as the tab, and a Dokumenty reselect fires once without navigating.
 * With the shell's Back handlers composed before the host, Back on an idle tab root returns to
 * Start (the host pops the tab) and the app stays in front.
 */
@RunWith(AndroidJUnit4::class)
class ShellTabSwitchInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController
    private var foldersMarker: MutableIntState = mutableIntStateOf(0)
    private var foldersReselections = 0

    @Test
    fun aTabSwitchKeepsStartBelowAndTerminyRestoresItsNestedList() {
        setHost()

        switchTo(Routes.DUE_DATES)
        assertEquals(Routes.DUE_DATES, currentRoute())
        assertEquals(Routes.DOCUMENTS, previousRoute())

        composeRule.runOnIdle {
            navController.navigate(Routes.documentList(DocumentListFilter.ALL, DocumentListOrigin.DueDates)) {
                launchSingleTop = true
            }
        }
        composeRule.waitForIdle()
        assertEquals(Routes.DOCUMENT_LIST, currentRoute())

        switchTo(Routes.DOCUMENTS)
        assertEquals(Routes.DOCUMENTS, currentRoute())

        switchTo(Routes.DUE_DATES)
        assertEquals("the tab restores its saved nested list", Routes.DOCUMENT_LIST, currentRoute())
        assertEquals("dueDates", originOfCurrentEntry())

        composeRule.runOnIdle { navController.popBackStack() }
        composeRule.waitForIdle()
        assertEquals("Back from the nested list returns to the Terminy root", Routes.DUE_DATES, currentRoute())
        assertEquals(Routes.DOCUMENTS, previousRoute())
    }

    @Test
    fun theStartTileMakesTheSameSwitchAsTheTerminyTab() {
        setHost()
        val callbacks = AppNavHostCallbacks(
            onAppLockConfirmed = {},
            onTrustedExternalActivityStarted = {},
            onDocumentsFirstFrame = {},
            onWelcomeBack = {},
            onTopLevelDestinationSelected = { route ->
                switchShellTab(
                    route = route,
                    currentRoute = navController.currentDestination?.route,
                    onFoldersReselected = { foldersReselections++ },
                    navController = navController
                )
            }
        )

        composeRule.runOnIdle { startDueDatesTileAction(callbacks)() }
        composeRule.waitForIdle()

        assertEquals(Routes.DUE_DATES, currentRoute())
        assertEquals("Start is kept below the tab", Routes.DOCUMENTS, previousRoute())
    }

    @Test
    fun aDokumentyReselectFiresOnceAndStays() {
        setHost()
        switchTo(Routes.FOLDERS)
        assertEquals(0, foldersReselections)

        switchTo(Routes.FOLDERS)
        assertEquals(1, foldersReselections)
        assertEquals(Routes.FOLDERS, currentRoute())

        switchTo(Routes.DUE_DATES)
        assertEquals("switching away is no reselect", 1, foldersReselections)
        assertEquals(Routes.DUE_DATES, currentRoute())
    }

    /**
     * Back on an idle tab root, pinned 2026-12-07 after the measurement on BeamDocs_D2 and
     * BeamDocs_D1: the shell's Back handlers are composed before the navigation host (as in
     * `NavGraph`), so the host's own handler is registered later and outranks the shell's
     * "move the task to the back" handler. Back from Dokumenty, Terminy and Opcje pops the tab
     * and shows Start with the app in front; on Start nothing in the app takes Back, so the
     * platform leaves the app.
     */
    @Test
    fun backOnAnIdleTabRootReturnsToStartAndTheAppStaysInFront() {
        setHost(withShellBackHandlers = true)

        for (tab in listOf(Routes.FOLDERS, Routes.DUE_DATES, Routes.SETTINGS)) {
            switchTo(tab)
            assertEquals(tab, currentRoute())

            pressBack()

            assertEquals("Back from $tab shows Start", Routes.DOCUMENTS, currentRoute())
            assertNull("Back from $tab leaves one Start entry", previousRoute())
            composeRule.runOnIdle {
                assertEquals(
                    "Back from $tab keeps the app in front",
                    Lifecycle.State.RESUMED,
                    composeRule.activity.lifecycle.currentState
                )
            }
        }

        composeRule.runOnIdle {
            assertFalse(
                "on Start no handler in the app takes Back",
                composeRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()
            )
        }
    }

    /**
     * The state difference measured on BeamDocs_D2 (2026-12-07): Back pops the tab entry, so the
     * tab opens fresh on its next visit; a tap on Start leaves the tab's state saved.
     */
    @Test
    fun aTabLeftByBackOpensFreshButATabLeftByTheStartTabKeepsItsState() {
        setHost(withShellBackHandlers = true)

        switchTo(Routes.FOLDERS)
        composeRule.runOnIdle { foldersMarker.intValue = 1 }
        switchTo(Routes.DOCUMENTS)
        switchTo(Routes.FOLDERS)
        assertEquals("a tap on Start keeps the tab's state", 1, composeRule.runOnIdle { foldersMarker.intValue })

        pressBack()
        assertEquals(Routes.DOCUMENTS, currentRoute())
        switchTo(Routes.FOLDERS)
        assertEquals("Back forgets the tab's state", 0, composeRule.runOnIdle { foldersMarker.intValue })
    }

    private fun setHost(withShellBackHandlers: Boolean = false) {
        composeRule.setContent {
            navController = rememberNavController()
            if (withShellBackHandlers) {
                val backStackEntry by navController.currentBackStackEntryAsState()
                ShellBackHandlers(
                    scanFlow = rememberScanFlowUiState(),
                    startupState = StartupState.Documents,
                    appLockState = AppLockUiState(isInitializing = false),
                    currentRoute = backStackEntry?.destination?.route
                )
            }
            NavHost(navController = navController, startDestination = Routes.DOCUMENTS) {
                composable(Routes.DOCUMENTS) { Text("start") }
                composable(Routes.FOLDERS) {
                    foldersMarker = rememberSaveable { mutableIntStateOf(0) }
                    Text("dokumenty")
                }
                composable(Routes.DUE_DATES) { Text("terminy") }
                composable(Routes.SETTINGS) { Text("opcje") }
                composable(
                    route = Routes.DOCUMENT_LIST,
                    arguments = listOf(
                        navArgument("filter") { type = NavType.StringType },
                        navArgument("origin") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { Text("list") }
            }
        }
        composeRule.waitForIdle()
    }

    private fun switchTo(route: String) {
        composeRule.runOnIdle {
            switchShellTab(
                route = route,
                currentRoute = navController.currentDestination?.route,
                onFoldersReselected = { foldersReselections++ },
                navController = navController
            )
        }
        composeRule.waitForIdle()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun currentRoute(): String? = composeRule.runOnIdle { navController.currentDestination?.route }

    private fun previousRoute(): String? =
        composeRule.runOnIdle { navController.previousBackStackEntry?.destination?.route }

    private fun originOfCurrentEntry(): String? =
        composeRule.runOnIdle { navController.currentBackStackEntry?.arguments?.getString("origin") }
}
