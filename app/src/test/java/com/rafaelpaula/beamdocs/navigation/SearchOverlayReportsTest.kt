package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.mutableStateOf
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * App Flow Search, report ownership (szukaj-b P1-AC2): the tabs and Scan follow only the committed
 * current entry's search report; an entry that leaves clears only its own. Checked on the shell's
 * own derivation, so "hidden" here is [BottomShellState.visible] being false.
 */
class SearchOverlayReportsTest {

    private val shell = AppShellUiState(
        mutableStateOf(0), mutableStateOf(false),
        mutableStateOf(false), SearchOverlayReports(), DocumentSelectionChromeHost()
    )
    private var current = START

    @Test
    fun aLateOpenReportFromTheLeavingEntryDoesNotHideTheTabs() {
        current = DOKUMENTY
        shell.onSearchOverlayChanged(ChromeOwnerId(START), true)

        assertTrue("tabs on the new entry", tabsVisible())
    }

    @Test
    fun aLateClearFromTheLeavingEntryDoesNotBringTheTabsBack() {
        shell.onSearchOverlayChanged(ChromeOwnerId(START), true)
        current = DOKUMENTY
        shell.onSearchOverlayChanged(ChromeOwnerId(DOKUMENTY), true)
        shell.onSearchOverlayChanged(ChromeOwnerId(START), false)

        assertFalse("tabs hidden over the new entry's search", tabsVisible())
    }

    @Test
    fun whileBothEntriesOverlapOnlyTheCurrentOneCounts() {
        shell.onSearchOverlayChanged(ChromeOwnerId(START), true)
        shell.onSearchOverlayChanged(ChromeOwnerId(DOKUMENTY), true)
        current = DOKUMENTY
        assertFalse("both open, current open", tabsVisible())

        shell.onSearchOverlayChanged(ChromeOwnerId(DOKUMENTY), false)
        assertTrue("current closed, the leaving entry's report ignored", tabsVisible())
    }

    @Test
    fun aReturnToAnEntryWhoseSearchStayedOpenHidesTheTabsWithoutANewReport() {
        shell.onSearchOverlayChanged(ChromeOwnerId(DOKUMENTY), true)
        current = DETAIL
        current = DOKUMENTY

        assertFalse("hidden from the first frame back", tabsVisible())
    }

    @Test
    fun aRepeatedReportKeepsTheSameState() {
        val reports = SearchOverlayReports()
        reports.publish(ChromeOwnerId(START), true)
        val owners = reports.openOwners
        reports.publish(ChromeOwnerId(START), true)
        reports.publish(ChromeOwnerId(DOKUMENTY), false)

        assertTrue("no new state for a repeat or a foreign clear", owners === reports.openOwners)
    }

    private fun tabsVisible(): Boolean = deriveAppShellLayout(
        currentRoute = Routes.FOLDERS,
        documentListOrigin = DocumentListOrigin.Folders,
        startupState = StartupState.Documents,
        shell = shell,
        scanFlow = testScanFlowUiState(),
        documentAcquisitionInProgress = false,
        listChrome = ListChrome.settled(true),
        isCurrentEntry = { it == current }
    ).bottomShellState.visible

    private companion object {
        const val START = "entry-start"
        const val DOKUMENTY = "entry-dokumenty"
        const val DETAIL = "entry-detail"
    }
}
