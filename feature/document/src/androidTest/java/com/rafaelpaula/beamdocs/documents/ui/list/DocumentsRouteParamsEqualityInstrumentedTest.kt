package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.material3.SnackbarHostState
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The documents route is skipped only while its parameters stay equal, and NavHost composes the
 * list destination again whenever it starts a transition. Two constructions from the same values
 * must therefore be equal, defaults included. Runs on the device: there a lambda written as a
 * default value is a new instance per construction, while the JVM hands back one instance.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsRouteParamsEqualityInstrumentedTest {

    private val snackbarHostState = SnackbarHostState()
    private val ownerId = ChromeOwnerId("documents")
    private val onSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit = { _, _ -> }
    private val onClick: () -> Unit = {}
    private val onDetail: (Long, String?) -> Unit = { _, _ -> }

    private fun chrome(isCurrentBackStackEntry: Boolean = true) = DocumentsRouteChrome(
        snackbarHostState = snackbarHostState,
        selectionChromeOwnerId = ownerId,
        onSelectionChromeChanged = onSelectionChromeChanged,
        onScanClick = onClick,
        onImportPdfClick = onClick,
        isCurrentBackStackEntry = isCurrentBackStackEntry
    )

    private fun navigation() = DocumentsRouteNavigation(
        onNavigateToDetail = onDetail,
        onNavigateToDocumentReminder = onDetail,
        onNavigateToReminders = onClick,
        onNavigateToSettings = onClick,
        onNavigateToSignDocument = onDetail
    )

    @Test
    fun chromeBuiltTwiceFromTheSameValuesIsEqual() {
        assertEquals(chrome(), chrome())
        assertEquals(chrome(isCurrentBackStackEntry = false), chrome(isCurrentBackStackEntry = false))
    }

    /** The destination becoming the current entry again must reach the route, so it is not skipped. */
    @Test
    fun chromeWithAnotherCurrentEntryValueIsNotEqual() {
        assertNotEquals(chrome(isCurrentBackStackEntry = true), chrome(isCurrentBackStackEntry = false))
    }

    @Test
    fun navigationBuiltTwiceFromTheSameValuesIsEqual() {
        assertEquals(navigation(), navigation())
    }
}
