package com.rafaelpaula.beamdocs.navigation

import android.view.KeyEvent
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Back from Detail onto a list is not previewed (2026-10-09): while the gesture is
 * held Detail stays where it is, fully drawn, and the list does not show through;
 * releasing it leaves Detail. Without the handler the navigation host drives the
 * pop transition with the finger.
 *
 * Activity 1.12+ routes `BackHandler` through `NavigationEvent` (T5a), so the
 * cancel, the single commit and a dialog's own Back are pinned here as well.
 */
@RunWith(AndroidJUnit4::class)
class DetailBackOnReleaseInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController
    private val dialogShown = mutableStateOf(false)
    private var detailBacks = 0

    @Test
    fun aHeldBackGestureLeavesDetailInPlaceAndReleaseLeavesIt() {
        setHost()
        openDetail()
        val settled = detailLeft()
        val dispatcher = composeRule.activity.onBackPressedDispatcher

        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(backEvent(progress = 0f))
            dispatcher.dispatchOnBackProgressed(backEvent(progress = 0.6f))
        }
        composeRule.waitForIdle()

        assertEquals("Detail held in place", settled, detailLeft(), 0.5f)
        assertEquals("Detail fully drawn", DetailColor, centerColor())
        assertEquals(Routes.DOCUMENT_DETAIL, navController.currentDestination?.route)

        composeRule.runOnIdle { dispatcher.onBackPressed() }
        composeRule.waitForIdle()

        assertEquals(Routes.DOCUMENTS, navController.currentDestination?.route)
    }

    @Test
    fun aCancelledBackGestureLeavesDetailInPlace() {
        setHost()
        openDetail()
        val settled = detailLeft()
        val dispatcher = composeRule.activity.onBackPressedDispatcher

        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(backEvent(progress = 0f))
            dispatcher.dispatchOnBackProgressed(backEvent(progress = 0.6f))
            dispatcher.dispatchOnBackCancelled()
        }
        composeRule.waitForIdle()

        assertEquals(Routes.DOCUMENT_DETAIL, navController.currentDestination?.route)
        assertEquals("no Back delivered", 0, detailBacks)
        assertEquals("Detail back in place", settled, detailLeft(), 0.5f)
        assertEquals("Detail fully drawn", DetailColor, centerColor())
    }

    @Test
    fun aCompletedBackGestureGoesBackExactlyOnce() {
        setHost()
        openDetail()
        val dispatcher = composeRule.activity.onBackPressedDispatcher

        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(backEvent(progress = 0f))
            dispatcher.dispatchOnBackProgressed(backEvent(progress = 0.6f))
            dispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        assertEquals("one Back delivered", 1, detailBacks)
        assertEquals(Routes.DOCUMENTS, navController.currentDestination?.route)
        assertEquals(RootRoute, navController.previousBackStackEntry?.destination?.route)
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    fun aDialogTakesBackWithoutClosingDetail() {
        setHost()
        openDetail()
        composeRule.runOnIdle { dialogShown.value = true }
        composeRule.onNodeWithText(DialogTitle).assertIsDisplayed()

        // A real key event goes to the focused window, which is the dialog's.
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        composeRule.waitForIdle()

        assertFalse("dialog dismissed", dialogShown.value)
        composeRule.onNodeWithText(DialogTitle).assertDoesNotExist()
        assertEquals(Routes.DOCUMENT_DETAIL, navController.currentDestination?.route)
        assertEquals("Detail's own Back untouched", 0, detailBacks)
    }

    private fun openDetail() {
        composeRule.runOnIdle {
            navController.navigate(Routes.DOCUMENTS)
            navController.navigate(Routes.documentDetail(DocumentId))
        }
        composeRule.waitForIdle()
    }

    private fun detailLeft(): Float =
        composeRule.onNodeWithTag(DetailTag).getUnclippedBoundsInRoot().left.value

    private fun centerColor(): Int {
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val color = pixels[pixels.width / 2, pixels.height / 2]
        return android.graphics.Color.rgb(
            (color.red * 255).toInt(),
            (color.green * 255).toInt(),
            (color.blue * 255).toInt()
        )
    }

    private fun backEvent(progress: Float) = BackEventCompat(
        touchX = 10f,
        touchY = 500f,
        progress = progress,
        swipeEdge = BackEventCompat.EDGE_LEFT
    )

    private fun setHost() {
        val motion = DocumentDetailMotion(reducedMotion = false, shiftPx = ShiftPx)
        composeRule.setContent {
            ScannerAppTheme {
                navController = rememberNavController()
                NavHost(navController = navController, startDestination = RootRoute) {
                    composable(RootRoute) { Text("root") }
                    composable(
                        route = Routes.DOCUMENTS,
                        exitTransition = { documentDetailSourceExit(motion) },
                        popEnterTransition = { documentDetailSourcePopEnter(motion) }
                    ) {
                        Box(Modifier.fillMaxSize().background(Color(ListColor))) { Text("list") }
                    }
                    composable(
                        route = Routes.DOCUMENT_DETAIL,
                        arguments = listOf(navArgument("id") { type = NavType.LongType }),
                        enterTransition = { documentDetailEnter(motion) },
                        popExitTransition = { documentDetailPopExit(motion) }
                    ) { entry ->
                        val previousRoute = remember(entry.id) {
                            navController.previousBackStackEntry?.destination?.route
                        }
                        DocumentDetailListBackHandler(previousRoute = previousRoute) {
                            detailBacks += 1
                            navController.popBackStack()
                        }
                        Box(Modifier.fillMaxSize().testTag(DetailTag).background(Color(DetailColor))) { Text("detail") }
                        if (dialogShown.value) {
                            BeamDialog(title = DialogTitle, onDismissRequest = { dialogShown.value = false })
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }
}

private const val DocumentId = 1L
private const val ShiftPx = 120
private const val DetailTag = "detail"
private const val RootRoute = "root"
private const val DialogTitle = "dialog"
private val DetailColor = android.graphics.Color.rgb(0xD0, 0x20, 0x20)
private val ListColor = android.graphics.Color.rgb(0x20, 0x20, 0xD0)
