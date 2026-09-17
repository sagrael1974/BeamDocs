package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A nested list keeps its query in the shared view model when Detail is closed or the screen
 * rotates, so its search bar must come back open with it; otherwise the list stays filtered
 * with no visible search.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsScreenStateRestorationInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun openListSearchBarSurvivesStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var state: DocumentsScreenState? = null
        restorationTester.setContent {
            state = rememberDocumentsScreenState()
        }
        composeRule.runOnIdle {
            assertFalse(state!!.isSearchMode)
            state!!.isSearchMode = true
            state = null
        }

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.runOnIdle {
            assertTrue(state!!.isSearchMode)
        }
    }
}
