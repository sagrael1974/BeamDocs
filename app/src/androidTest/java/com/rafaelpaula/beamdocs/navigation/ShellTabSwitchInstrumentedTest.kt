package com.rafaelpaula.beamdocs.navigation

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The one tab switch ([switchShellTab], behind [navigateToShellDestination]) on a real navigation
 * host with the shell's routes: Start stays at the bottom of the back stack, each tab restores its
 * own saved stack (a nested list opened from Terminy comes back with it), the Start tile `Terminy`
 * makes the same switch as the tab, and a Dokumenty reselect fires once without navigating.
 */
@RunWith(AndroidJUnit4::class)
class ShellTabSwitchInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController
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

    private fun setHost() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController = navController, startDestination = Routes.DOCUMENTS) {
                composable(Routes.DOCUMENTS) { Text("start") }
                composable(Routes.FOLDERS) { Text("dokumenty") }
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

    private fun currentRoute(): String? = composeRule.runOnIdle { navController.currentDestination?.route }

    private fun previousRoute(): String? =
        composeRule.runOnIdle { navController.previousBackStackEntry?.destination?.route }

    private fun originOfCurrentEntry(): String? =
        composeRule.runOnIdle { navController.currentBackStackEntry?.arguments?.getString("origin") }
}
