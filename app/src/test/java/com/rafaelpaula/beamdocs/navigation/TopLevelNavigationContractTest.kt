package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertFalse(topLevelRoutes.contains(Routes.SCAN))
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
    fun `bottom shell state keeps visible and scan enabled separate`() {
        val idleState = deriveBottomShellState(
            presentation = ShellPresentation.TopLevel,
            selectedDestination = BottomDestination.Start,
            documentAcquisitionInProgress = false,
            appLockInitializing = false,
            appLocked = false,
            selectionModeActive = false,
            listChromeVisible = true
        )

        assertTrue(idleState.visible)
        assertTrue(idleState.scanEnabled)
        assertEquals(BottomDestination.Start, idleState.selectedDestination)

        val acquiringState = deriveBottomShellState(
            presentation = ShellPresentation.TopLevel,
            selectedDestination = BottomDestination.Start,
            documentAcquisitionInProgress = true,
            appLockInitializing = false,
            appLocked = false,
            selectionModeActive = false,
            listChromeVisible = true
        )

        assertTrue(acquiringState.visible)
        assertFalse(acquiringState.scanEnabled)
        assertEquals(BottomDestination.Start, acquiringState.selectedDestination)
    }

    @Test
    fun `bottom shell hides on fullscreen task and selection mode`() {
        val fullscreenState = deriveBottomShellState(
            presentation = ShellPresentation.TaskFullscreen,
            selectedDestination = null,
            documentAcquisitionInProgress = false,
            appLockInitializing = false,
            appLocked = false,
            selectionModeActive = false,
            listChromeVisible = true
        )

        assertFalse(fullscreenState.visible)
        assertFalse(fullscreenState.scanEnabled)
        assertNull(fullscreenState.selectedDestination)

        val selectionState = deriveBottomShellState(
            presentation = ShellPresentation.TopLevel,
            selectedDestination = BottomDestination.Start,
            documentAcquisitionInProgress = false,
            appLockInitializing = false,
            appLocked = false,
            selectionModeActive = true,
            listChromeVisible = true
        )

        assertFalse(selectionState.visible)
        assertFalse(selectionState.scanEnabled)
        assertNull(selectionState.selectedDestination)
    }

    @Test
    fun `bottom shell hides while a destination's full-screen search is open`() {
        val searchState = deriveBottomShellState(
            presentation = ShellPresentation.TopLevel,
            selectedDestination = BottomDestination.Start,
            documentAcquisitionInProgress = false,
            appLockInitializing = false,
            appLocked = false,
            selectionModeActive = false,
            listChromeVisible = true,
            searchOverlayActive = true
        )

        assertFalse(searchState.visible)
        assertFalse(searchState.scanEnabled)
        assertNull(searchState.selectedDestination)
    }

    @Test
    fun `document list selected destination comes from origin`() {
        assertEquals(
            ShellPresentation.NestedWithShell,
            shellPresentationForRoute(Routes.DOCUMENT_LIST)
        )
        assertEquals(
            BottomDestination.Start,
            selectedBottomDestinationForRoute(Routes.DOCUMENT_LIST, DocumentListOrigin.Start)
        )
        assertEquals(
            BottomDestination.Folders,
            selectedBottomDestinationForRoute(Routes.DOCUMENT_LIST, DocumentListOrigin.Folders)
        )
        assertEquals(
            BottomDestination.Favorites,
            selectedBottomDestinationForRoute(Routes.DOCUMENT_LIST, DocumentListOrigin.Favorites)
        )
        assertEquals(
            BottomDestination.Folders,
            selectedBottomDestinationForRoute(Routes.FOLDERS, DocumentListOrigin.Start)
        )
    }

    @Test
    fun `reminders keep the shell and follow the origin tab`() {
        assertEquals(
            ShellPresentation.NestedWithShell,
            shellPresentationForRoute(Routes.DOCUMENT_REMINDERS)
        )
        assertEquals(
            BottomDestination.Start,
            selectedBottomDestinationForRoute(Routes.DOCUMENT_REMINDERS, DocumentListOrigin.Start)
        )
        assertEquals(
            BottomDestination.Folders,
            selectedBottomDestinationForRoute(Routes.DOCUMENT_REMINDERS, DocumentListOrigin.Folders)
        )
        assertEquals(
            BottomDestination.Favorites,
            selectedBottomDestinationForRoute(
                Routes.DOCUMENT_REMINDERS,
                DocumentListOrigin.Favorites
            )
        )
        assertEquals(
            BottomDestination.Start,
            selectedBottomDestinationForRoute(Routes.DOCUMENT_REMINDERS, null)
        )
    }

    @Test
    fun `reminders route carries the origin argument`() {
        assertEquals("documents/reminders?origin={origin}", Routes.DOCUMENT_REMINDERS)
        assertEquals(
            "documents/reminders?origin=start",
            Routes.documentReminders(DocumentListOrigin.Start)
        )
        assertEquals(
            "documents/reminders?origin=folders",
            Routes.documentReminders(DocumentListOrigin.Folders)
        )
        assertEquals(
            "documents/reminders?origin=favorites",
            Routes.documentReminders(DocumentListOrigin.Favorites)
        )
    }

    @Test
    fun `shell presentation hides bottom shell on task routes`() {
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.DOCUMENTS))
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.FOLDERS))
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.FAVORITES))
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.SETTINGS))
        assertEquals(ShellPresentation.NestedWithShell, shellPresentationForRoute(Routes.DOCUMENT_LIST))
        assertEquals(
            ShellPresentation.NestedWithShell,
            shellPresentationForRoute(Routes.DOCUMENT_REMINDERS)
        )

        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.PDF_VIEWER))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.DOCUMENT_DETAIL))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.POST_SCAN_REVIEW))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.POST_SCAN_REVIEW_SESSION))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.SETTINGS_BACKUP))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.SETTINGS_PRIVACY))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.SETTINGS_SIGNATURE))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.WELCOME_VALUE))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.FREE_PRO_INFO))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute(Routes.PAYWALL))
    }

    /**
     * Detail draws the shared host state above its own dock. A shell host there
     * put "signed copy saved" over Share / Sign / Remind / More on a device, and
     * a second host would show every message twice.
     */
    @Test
    fun `detail hosts shell snackbars above its dock instead of the shell`() {
        assertFalse(shellRendersSnackbarHost(Routes.DOCUMENT_DETAIL))

        listOf(
            Routes.DOCUMENTS,
            Routes.FOLDERS,
            Routes.FAVORITES,
            Routes.SETTINGS,
            Routes.DOCUMENT_LIST,
            Routes.DOCUMENT_REMINDERS,
            Routes.PDF_VIEWER,
            Routes.POST_SCAN_REVIEW,
            Routes.POST_SCAN_REVIEW_SESSION,
            null
        ).forEach { route ->
            assertTrue("shell must host snackbars on $route", shellRendersSnackbarHost(route))
        }
    }

    @Test
    fun `a signing request arms only its own document and fires once`() {
        val coordinator = DocumentTransitionCoordinator()

        coordinator.requestSigning(documentId = 7L)

        assertTrue(coordinator.shouldStartSigning(7L))
        assertFalse(coordinator.shouldStartSigning(8L))
        coordinator.consumeSigningRequest(8L)
        assertTrue("another document must not consume it", coordinator.shouldStartSigning(7L))
        coordinator.consumeSigningRequest(7L)
        assertFalse(coordinator.shouldStartSigning(7L))
    }

    @Test
    fun `opening a document without signing drops a stale signing request`() {
        val coordinator = DocumentTransitionCoordinator()
        coordinator.requestSigning(documentId = 7L)

        coordinator.clearSigningRequest()

        assertFalse(coordinator.shouldStartSigning(7L))
    }

    @Test
    fun `top level route keeps list chrome visible after a stale detail transition`() {
        val coordinator = DocumentTransitionCoordinator()
        coordinator.beginDetailEntry()

        assertTrue(
            isListChromeVisible(
                documentTransitionCoordinator = coordinator,
                currentRoute = Routes.DOCUMENTS,
                currentDocumentId = null
            )
        )
    }

    @Test
    fun `embedded scan action follows shell scan enabled state`() {
        assertTrue(
            shouldEnableEmbeddedScanAction(
                shellState = BottomShellState(
                    visible = true,
                    scanEnabled = true,
                    selectedDestination = BottomDestination.Start
                ),
                documentAcquisitionInProgress = false
            )
        )
        assertTrue(
            shouldEnableEmbeddedScanAction(
                shellState = BottomShellState(
                    visible = true,
                    scanEnabled = true,
                    selectedDestination = BottomDestination.Folders
                ),
                documentAcquisitionInProgress = false
            )
        )
        assertFalse(
            shouldEnableEmbeddedScanAction(
                shellState = BottomShellState(
                    visible = true,
                    scanEnabled = true,
                    selectedDestination = BottomDestination.Start
                ),
                documentAcquisitionInProgress = true
            )
        )
        assertFalse(
            shouldEnableEmbeddedScanAction(
                shellState = BottomShellState(
                    visible = false,
                    scanEnabled = false,
                    selectedDestination = null
                ),
                documentAcquisitionInProgress = false
            )
        )
    }

    @Test
    fun `embedded scan action hides on first-start Home welcome`() {
        val visibleHomeShell = BottomShellState(
            visible = true,
            scanEnabled = true,
            selectedDestination = BottomDestination.Start
        )

        assertFalse(
            shouldShowEmbeddedScanAction(
                shellState = visibleHomeShell,
                homeEmptyWelcomeVisible = true,
                isFoldersRootWithoutCustomFoldersVisible = false
            )
        )
        assertTrue(
            shouldShowEmbeddedScanAction(
                shellState = visibleHomeShell,
                homeEmptyWelcomeVisible = false,
                isFoldersRootWithoutCustomFoldersVisible = false
            )
        )
        assertFalse(
            shouldShowEmbeddedScanAction(
                shellState = visibleHomeShell.copy(visible = false),
                homeEmptyWelcomeVisible = false,
                isFoldersRootWithoutCustomFoldersVisible = false
            )
        )
    }

    @Test
    fun `embedded scan action hides on empty Folders root without custom folders`() {
        val visibleFoldersShell = BottomShellState(
            visible = true,
            scanEnabled = true,
            selectedDestination = BottomDestination.Folders
        )

        assertFalse(
            shouldShowEmbeddedScanAction(
                shellState = visibleFoldersShell,
                homeEmptyWelcomeVisible = false,
                isFoldersRootWithoutCustomFoldersVisible = true
            )
        )
        assertTrue(
            shouldShowEmbeddedScanAction(
                shellState = visibleFoldersShell,
                homeEmptyWelcomeVisible = false,
                isFoldersRootWithoutCustomFoldersVisible = false
            )
        )
    }

    @Test
    fun `empty Folders root scan suppression is scoped to Folders route`() {
        assertTrue(
            shouldSuppressScanForFoldersRootWithoutCustomFolders(
                route = Routes.FOLDERS,
                isFoldersRootWithoutCustomFoldersVisible = true
            )
        )
        assertFalse(
            shouldSuppressScanForFoldersRootWithoutCustomFolders(
                route = Routes.SETTINGS,
                isFoldersRootWithoutCustomFoldersVisible = true
            )
        )
        assertFalse(
            shouldSuppressScanForFoldersRootWithoutCustomFolders(
                route = Routes.DOCUMENTS,
                isFoldersRootWithoutCustomFoldersVisible = true
            )
        )
        assertFalse(
            shouldSuppressScanForFoldersRootWithoutCustomFolders(
                route = Routes.FOLDERS,
                isFoldersRootWithoutCustomFoldersVisible = false
            )
        )
        assertTrue(
            shouldSuppressScanForFoldersRootWithoutCustomFolders(
                route = Routes.FOLDERS,
                isFoldersRootWithoutCustomFoldersVisible = null
            )
        )
        assertFalse(
            shouldSuppressScanForFoldersRootWithoutCustomFolders(
                route = Routes.SETTINGS,
                isFoldersRootWithoutCustomFoldersVisible = null
            )
        )
    }

}
