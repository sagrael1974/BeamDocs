package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the overlay promises its tab: the field is on screen however far the tab was scrolled,
 * and the tab underneath takes no touch while the overlay covers it.
 */
@RunWith(AndroidJUnit4::class)
class SearchOverlayInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun fieldIsShownAndFocusedWhenOpenedFromAScrolledList() {
        var open by mutableStateOf(false)
        var openRequestVersion by mutableIntStateOf(0)
        val listState = LazyListState()
        composeRule.setContent {
            ScannerAppTheme {
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(List(RowCount) { it }) { index -> Text("row $index", Modifier.height(RowHeight)) }
                    }
                    OverlayUnderTest(open = open, openRequestVersion = openRequestVersion)
                }
            }
        }
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(RowCount - 1) } }

        composeRule.runOnIdle {
            open = true
            openRequestVersion += 1
        }

        field().assertIsDisplayed()
        field().assertIsFocused()
    }

    @Test
    fun tabUnderneathTakesNoTouchWhileTheOverlayCoversIt() {
        var clicks by mutableIntStateOf(0)
        composeRule.setContent {
            ScannerAppTheme {
                Box(Modifier.fillMaxSize()) {
                    TextButton(onClick = { clicks += 1 }, modifier = Modifier.fillMaxSize()) {
                        Text("tab content")
                    }
                    OverlayUnderTest(open = true, openRequestVersion = 0)
                }
            }
        }

        // The lower half is the overlay's empty result area, directly over the tab's button.
        composeRule.onRoot().performTouchInput { click(percentOffset(0.5f, 0.8f)) }

        composeRule.runOnIdle { assertEquals(0, clicks) }
    }

    @Composable
    private fun OverlayUnderTest(open: Boolean, openRequestVersion: Int) {
        var query by remember { mutableStateOf("") }
        SearchOverlay(
            visible = open,
            field = SearchOverlayField(
                query = query,
                placeholder = "search",
                openRequestVersion = openRequestVersion,
                onQueryChange = { query = it },
                onFocusChanged = {},
                onClose = {}
            ),
            selection = null,
            horizontalPadding = BeamUi.space16
        ) {
            Box(Modifier.fillMaxWidth())
        }
    }

    private fun field() = composeRule.onNode(hasSetTextAction(), useUnmergedTree = true)

    private companion object {
        const val RowCount = 60
        val RowHeight = 64.dp
    }
}
