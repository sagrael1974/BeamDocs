package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.material3.SnackbarHostState
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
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
    private var current = true
    private val currentEntry = DocumentsCurrentEntry(changes = emptyFlow()) { current }

    private fun chrome() = DocumentsRouteChrome(
        snackbarHostState = snackbarHostState,
        onSearchOverlayChanged = NoSearchOverlay,
        selectionChromeOwnerId = ownerId,
        onSelectionChromeChanged = onSelectionChromeChanged,
        onScanClick = onClick,
        onImportPdfClick = onClick,
        currentEntry = currentEntry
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
    }

    /** The current entry changing is observed by the route's claim, not by recomposing the route. */
    @Test
    fun chromeStaysEqualWhenTheCurrentEntryChanges() {
        val before = chrome()
        current = false
        assertEquals(before, chrome())
    }

    @Test
    fun navigationBuiltTwiceFromTheSameValuesIsEqual() {
        assertEquals(navigation(), navigation())
    }
}
