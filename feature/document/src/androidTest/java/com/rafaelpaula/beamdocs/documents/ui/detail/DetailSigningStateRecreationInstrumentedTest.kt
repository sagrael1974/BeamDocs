package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Rotating while signing in Detail recreates the activity. Signing has to be on
 * screen again afterwards, while another document still starts unarmed.
 */
class DetailSigningStateRecreationInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var documentId by mutableLongStateOf(1L)
    private lateinit var signing: DocumentDetailSigningState

    @Test
    fun signingSurvivesRecreation() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { signing = rememberDocumentDetailSigningState(documentId) }
        composeRule.runOnIdle { signing.signingMode = true }

        restoration.emulateSavedInstanceStateRestore()

        composeRule.runOnIdle { assertTrue("signing mode after recreation", signing.signingMode) }
    }

    @Test
    fun anotherDocumentStartsUnarmed() {
        composeRule.setContent { signing = rememberDocumentDetailSigningState(documentId) }
        composeRule.runOnIdle { signing.signingMode = true }

        composeRule.runOnIdle { documentId = 2L }

        composeRule.runOnIdle { assertFalse("signing mode on another document", signing.signingMode) }
    }
}
