package com.rafaelpaula.beamdocs.signatures.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test

/**
 * The session key is what tells the signing ViewModel a rotation from a new start:
 * a recreated activity keeps the key, leaving signing and starting again does not.
 */
class SigningSessionKeyInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var signing by mutableStateOf(true)
    private var key: String? = null

    @Test
    fun aRecreatedSessionKeepsItsKey() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { key = rememberSigningSessionKey() }
        val beforeRecreation = composeRule.runOnIdle { key }

        restoration.emulateSavedInstanceStateRestore()

        assertNotNull(beforeRecreation)
        assertEquals(beforeRecreation, composeRule.runOnIdle { key })
    }

    @Test
    fun signingAgainGetsANewKey() {
        composeRule.setContent {
            if (signing) key = rememberSigningSessionKey()
        }
        val firstSession = composeRule.runOnIdle { key }

        composeRule.runOnIdle { signing = false }
        composeRule.runOnIdle { signing = true }

        assertNotNull(firstSession)
        assertNotEquals(firstSession, composeRule.runOnIdle { key })
    }
}
