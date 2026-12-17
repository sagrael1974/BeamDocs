package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The list under Detail keeps its bottom clearance while Detail is the current route: the shell
 * keeps the bottom slot measured, so the list viewport does not grow into the space the tabs held
 * and does not compose the row they covered.
 */
@RunWith(AndroidJUnit4::class)
class DetailBottomSlotInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val route = mutableStateOf(Routes.DOCUMENTS)

    @Test
    fun theListUnderDetailKeepsItsBottomClearance() {
        setShell()
        val listOnTop = listBottom()

        composeRule.runOnIdle { route.value = Routes.DOCUMENT_DETAIL }
        composeRule.waitForIdle()

        assertEquals(listOnTop.value, listBottom().value, 0.5f)
    }

    @Test
    fun theListKeepsItsBottomClearanceWhenDetailCloses() {
        setShell()
        composeRule.runOnIdle { route.value = Routes.DOCUMENT_DETAIL }
        composeRule.waitForIdle()
        val listUnderDetail = listBottom()

        composeRule.runOnIdle { route.value = Routes.DOCUMENTS }
        composeRule.waitForIdle()

        assertEquals(listUnderDetail.value, listBottom().value, 0.5f)
    }

    private fun listBottom() = composeRule.onNodeWithTag(LIST_TAG).getUnclippedBoundsInRoot().bottom

    /** AppShellSurface's slot and destination, with the layout from the shell's own rule. */
    private fun setShell() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = ThemeMode.DARK) {
                val anchor = remember { BottomShellSnackbarAnchor() }
                val shell = remember {
                    AppShellUiState(
                        mutableStateOf(0), mutableStateOf(false),
                        mutableStateOf(false), SearchOverlayReports(), DocumentSelectionChromeHost()
                    )
                }
                val scanFlow = rememberScanFlowUiState()
                val onList = route.value != Routes.DOCUMENT_DETAIL
                val layout = deriveAppShellLayout(
                    currentRoute = route.value,
                    documentListOrigin = DocumentListOrigin.Start,
                    startupState = StartupState.Documents,
                    shell = shell,
                    scanFlow = scanFlow,
                    documentAcquisitionInProgress = false,
                    listChrome = ListChrome.settled(onList),
                    isCurrentEntry = { false }
                )
                Scaffold(
                    bottomBar = {
                        if (layout.renderBottomShellSlot) {
                            BottomShellSlot(
                                selectedDestination = layout.bottomShellState.selectedDestination,
                                selectionChrome = null,
                                normalShellVisible = layout.bottomShellState.visible,
                                enabled = layout.bottomShellSlotEnabled,
                                onDestinationClick = {},
                                snackbarAnchor = anchor
                            )
                        }
                    },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = MaterialTheme.colorScheme.background
                ) { shellPadding ->
                    TopLevelDestination(shellPadding) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().testTag(LIST_TAG),
                            contentPadding = PaddingValues(bottom = BeamUi.topLevelBottomShellListPadding)
                        ) {
                            items(ROWS) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(BeamUi.documentCardOuterMinHeight)
                                        .background(Color.DarkGray)
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        const val LIST_TAG = "list"
        const val ROWS = 30
    }
}
