package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopLevelNavigationContractTest {

    @Test
    fun `bottom navigation exposes Start Dokumenty Terminy and Opcje only`() {
        assertEquals(
            setOf(
                Routes.DOCUMENTS,
                Routes.FOLDERS,
                Routes.DUE_DATES,
                Routes.SETTINGS
            ),
            topLevelRoutes
        )
        assertFalse(topLevelRoutes.contains(Routes.DOCUMENT_LIST))
        assertFalse(topLevelRoutes.contains(Routes.SCAN))
    }

    @Test
    fun `the tab order is declared once and the bar and the rail render it`() {
        val order = listOf(
            BottomDestination.Start,
            BottomDestination.Folders,
            BottomDestination.DueDates,
            BottomDestination.Settings
        )
        assertEquals(order, BottomDestination.entries)
        assertEquals(order, bottomDestinations)
        assertEquals(
            listOf(Routes.DOCUMENTS, Routes.FOLDERS, Routes.DUE_DATES, Routes.SETTINGS),
            bottomDestinations.map { it.route }
        )
        assertEquals(bottomDestinations.map { it.route }.toSet(), topLevelRoutes)
    }

    @Test
    fun `the Start tile Terminy switches to the Terminy tab through the shell tab switch`() {
        val selected = mutableListOf<String>()
        val callbacks = AppNavHostCallbacks(
            onAppLockConfirmed = {},
            onTrustedExternalActivityStarted = {},
            onDocumentsFirstFrame = {},
            onWelcomeBack = {},
            onTopLevelDestinationSelected = { route -> selected += route }
        )

        startDueDatesTileAction(callbacks)()

        assertEquals(listOf(Routes.DUE_DATES), selected)
    }

    @Test
    fun `Terminy is a top-level tab on the dueDates route`() {
        assertEquals("dueDates", Routes.DUE_DATES)
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.DUE_DATES))
        assertEquals(
            BottomDestination.DueDates,
            selectedBottomDestinationForRoute(Routes.DUE_DATES, null)
        )
        assertEquals(BottomDestination.DueDates, BottomDestination.fromRoute("dueDates"))
        // The old Ważne tab and the nested Terminy list are gone.
        assertNull(BottomDestination.fromRoute("favorites"))
        assertEquals(ShellPresentation.TaskFullscreen, shellPresentationForRoute("favorites"))
        assertEquals(
            ShellPresentation.TaskFullscreen,
            shellPresentationForRoute("documents/reminders?origin={origin}")
        )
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
                currentRoute = Routes.DUE_DATES,
                preparingReviewTransitionActive = false,
                appLockInitializing = false,
                appLocked = false
            )
        )
        assertTrue(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.SETTINGS,
                preparingReviewTransitionActive = false,
                appLockInitializing = false,
                appLocked = false
            )
        )
        assertFalse(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.DOCUMENT_LIST,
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
                currentRoute = Routes.DUE_DATES,
                preparingReviewTransitionActive = true,
                appLockInitializing = false,
                appLocked = false
            )
        )
        assertFalse(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.DUE_DATES,
                preparingReviewTransitionActive = false,
                appLockInitializing = true,
                appLocked = false
            )
        )
        assertFalse(
            shouldMoveTaskToBackOnTopLevelBack(
                currentRoute = Routes.DUE_DATES,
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
            BottomDestination.DueDates,
            selectedBottomDestinationForRoute(Routes.DOCUMENT_LIST, DocumentListOrigin.DueDates)
        )
        assertEquals(
            BottomDestination.Start,
            selectedBottomDestinationForRoute(Routes.DOCUMENT_LIST, null)
        )
        assertEquals(
            BottomDestination.Folders,
            selectedBottomDestinationForRoute(Routes.FOLDERS, DocumentListOrigin.Start)
        )
    }

    @Test
    fun `the Terminy empty-state list carries the dueDates origin`() {
        assertEquals(
            "documents/list/all?origin=dueDates",
            Routes.documentList(DocumentListFilter.ALL, DocumentListOrigin.DueDates)
        )
        assertEquals(DocumentListOrigin.DueDates, DocumentListOrigin.fromRouteKey("dueDates"))
        assertNull(DocumentListOrigin.fromRouteKey("favorites"))
        assertEquals(TopLevelDestinationKey.DueDates, DocumentListOrigin.DueDates.toTopLevelDestinationKey())
        assertEquals(TopLevelDestinationKey.Home, DocumentListOrigin.Start.toTopLevelDestinationKey())
        assertEquals(TopLevelDestinationKey.Folders, DocumentListOrigin.Folders.toTopLevelDestinationKey())
    }

    @Test
    fun `shell presentation hides bottom shell on task routes`() {
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.DOCUMENTS))
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.FOLDERS))
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.DUE_DATES))
        assertEquals(ShellPresentation.TopLevel, shellPresentationForRoute(Routes.SETTINGS))
        assertEquals(ShellPresentation.NestedWithShell, shellPresentationForRoute(Routes.DOCUMENT_LIST))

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
            Routes.DUE_DATES,
            Routes.SETTINGS,
            Routes.DOCUMENT_LIST,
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
                homeEmptyWelcomeVisible = true
            )
        )
        assertTrue(
            shouldShowEmbeddedScanAction(
                shellState = visibleHomeShell,
                homeEmptyWelcomeVisible = false
            )
        )
        assertFalse(
            shouldShowEmbeddedScanAction(
                shellState = visibleHomeShell.copy(visible = false),
                homeEmptyWelcomeVisible = false
            )
        )
    }

    @Test
    fun `embedded scan action shows on every document tab and hides on Settings`() {
        // Foldery shows Scan with or without custom folders: a scan lands in
        // Unfiled, so an empty folder list is no reason to hide it. Settings is
        // not a document surface and carries no Scan.
        BottomDestination.entries.forEach { destination ->
            val shell = BottomShellState(
                visible = true,
                scanEnabled = true,
                selectedDestination = destination
            )
            assertEquals(
                destination.name,
                destination != BottomDestination.Settings,
                shouldShowEmbeddedScanAction(
                    shellState = shell,
                    homeEmptyWelcomeVisible = false
                )
            )
        }
    }
}
