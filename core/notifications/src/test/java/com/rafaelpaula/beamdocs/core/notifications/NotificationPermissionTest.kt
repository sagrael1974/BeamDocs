package com.rafaelpaula.beamdocs.core.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPermissionTest {

    @Test
    fun belowTiramisuPostingIsAllowedWithoutAskingForTheRuntimeGrant() {
        var asked = false

        val canPost = NotificationPermission.canPost(sdkInt = 32) {
            asked = true
            false
        }

        assertTrue(canPost)
        assertFalse("the runtime grant does not exist below API 33", asked)
    }

    @Test
    fun onTiramisuTheGrantedRuntimePermissionAllowsPosting() {
        assertTrue(NotificationPermission.canPost(sdkInt = 33) { true })
    }

    @Test
    fun onTiramisuTheDeniedRuntimePermissionBlocksPosting() {
        assertFalse(NotificationPermission.canPost(sdkInt = 33) { false })
    }

    @Test
    fun aboveTiramisuTheRuntimePermissionStillDecides() {
        assertTrue(NotificationPermission.canPost(sdkInt = 36) { true })
        assertFalse(NotificationPermission.canPost(sdkInt = 36) { false })
    }
}
