package com.rafaelpaula.beamdocs.settings.ui.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** B3-AC4: the create rule is at least 8 characters and two equal fields; restore keeps 8 alone. */
class BdbakPasswordRulesTest {

    @Test
    fun `creating refuses seven characters even when both fields match`() {
        assertFalse(BdbakPasswordRules.canCreate("Synthe7", "Synthe7"))
    }

    @Test
    fun `creating accepts eight equal characters`() {
        assertTrue(BdbakPasswordRules.canCreate("Synthe-8", "Synthe-8"))
    }

    @Test
    fun `creating refuses eight characters when the second field differs`() {
        assertFalse(BdbakPasswordRules.canCreate("Synthe-8", "Synthe-9"))
        assertFalse(BdbakPasswordRules.canCreate("Synthe-8", ""))
        assertFalse(BdbakPasswordRules.canCreate("Synthe-8", "Synthe-8x"))
    }

    @Test
    fun `creating refuses two empty fields`() {
        assertFalse(BdbakPasswordRules.canCreate("", ""))
    }

    @Test
    fun `restoring needs one character and nothing else`() {
        // B4-AC6: an archive made under an older or another rule must still open.
        assertFalse(BdbakPasswordRules.canRestore(""))
        assertTrue(BdbakPasswordRules.canRestore("S"))
        assertTrue(BdbakPasswordRules.canRestore("Synthe7"))
        assertTrue(BdbakPasswordRules.canRestore("Synthe-8"))
    }

    @Test
    fun `the mismatch shows only once the second field holds something different`() {
        assertFalse(BdbakPasswordRules.showsMismatch("Synthe-8", ""))
        assertFalse(BdbakPasswordRules.showsMismatch("Synthe-8", "Synthe-8"))
        assertTrue(BdbakPasswordRules.showsMismatch("Synthe-8", "Synthe"))
        assertTrue(BdbakPasswordRules.showsMismatch("", "x"))
    }
}
