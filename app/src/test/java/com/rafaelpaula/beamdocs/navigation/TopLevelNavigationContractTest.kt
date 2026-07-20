package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopLevelNavigationContractTest {

    @Test
    fun `bottom navigation exposes Start Foldery Ulubione and Settings only`() {
        assertEquals(
            setOf(
                Routes.DOCUMENTS,
                Routes.FOLDERS,
                Routes.FAVORITES,
                Routes.SETTINGS
            ),
            topLevelRoutes
        )
        assertFalse(topLevelRoutes.contains(Routes.DOCUMENT_REMINDERS))
    }

    @Test
    fun `back from secondary top level tabs moves task back instead of returning home`() {
        assertFalse(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.DOCUMENTS,
                preparingReviewTransitionActive = false,
                appLockInitializing = false,
                appLocked = false
            )
        )
        assertTrue(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.FOLDERS,
                preparingReviewTransitionActive = false,
                appLockInitializing = false,
                appLocked = false
            )
        )
        assertTrue(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.FAVORITES,
                preparingReviewTransitionActive = false,
                appLockInitializing = false,
                appLocked = false
            )
        )
        assertFalse(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.DOCUMENT_REMINDERS,
                preparingReviewTransitionActive = false,
                appLockInitializing = false,
                appLocked = false
            )
        )
    }

    @Test
    fun `top level back is suppressed during app lock and scan review handoff`() {
        assertFalse(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.FAVORITES,
                preparingReviewTransitionActive = true,
                appLockInitializing = false,
                appLocked = false
            )
        )
        assertFalse(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.FAVORITES,
                preparingReviewTransitionActive = false,
                appLockInitializing = true,
                appLocked = false
            )
        )
        assertFalse(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.FAVORITES,
                preparingReviewTransitionActive = false,
                appLockInitializing = false,
                appLocked = true
            )
        )
    }

    @Test
    fun `scan fab is hidden on Foldery and Settings`() {
        assertTrue(
            shouldShowScanFab(
                currentRoute = Routes.DOCUMENTS,
                showShell = true,
                appLockInitializing = false,
                appLocked = false,
                documentSelectionActive = false,
                homeEmptyWelcomeVisible = false,
                listChromeVisible = true
            )
        )
        assertFalse(
            shouldShowScanFab(
                currentRoute = Routes.FOLDERS,
                showShell = true,
                appLockInitializing = false,
                appLocked = false,
                documentSelectionActive = false,
                homeEmptyWelcomeVisible = false,
                listChromeVisible = true
            )
        )
        assertFalse(
            shouldShowScanFab(
                currentRoute = Routes.SETTINGS,
                showShell = true,
                appLockInitializing = false,
                appLocked = false,
                documentSelectionActive = false,
                homeEmptyWelcomeVisible = false,
                listChromeVisible = true
            )
        )
    }
}
