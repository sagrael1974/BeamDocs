package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class DocumentWorkspaceModeTest {

    @Test
    fun `document detail route contract carries only document id`() {
        assertEquals("documentDetail/{id}", Routes.DOCUMENT_DETAIL)
        assertEquals("documentDetail/42", Routes.documentDetail(42L))
    }

    @Test
    fun `non detail routes have no document workspace mode`() {
        assertEquals(
            DocumentWorkspaceMode.None,
            deriveDocumentWorkspaceMode(
                currentRoute = Routes.DOCUMENTS,
                documentId = 42L,
                transitionOrigin = origin(42L, TopLevelDestinationKey.Home)
            )
        )
    }

    @Test
    fun `detail route derives document workspace from matching typed origin`() {
        assertEquals(
            DocumentWorkspaceMode.Document(
                documentId = 42L,
                origin = TopLevelDestinationKey.Folders
            ),
            deriveDocumentWorkspaceMode(
                currentRoute = Routes.DOCUMENT_DETAIL,
                documentId = 42L,
                transitionOrigin = origin(42L, TopLevelDestinationKey.Folders)
            )
        )
    }

    @Test
    fun `detail route falls back to unknown when origin is absent or stale`() {
        assertEquals(
            DocumentWorkspaceMode.Document(
                documentId = 42L,
                origin = TopLevelDestinationKey.Unknown
            ),
            deriveDocumentWorkspaceMode(
                currentRoute = Routes.DOCUMENT_DETAIL,
                documentId = 42L,
                transitionOrigin = null
            )
        )
        assertEquals(
            DocumentWorkspaceMode.Document(
                documentId = 42L,
                origin = TopLevelDestinationKey.Unknown
            ),
            deriveDocumentWorkspaceMode(
                currentRoute = Routes.DOCUMENT_DETAIL,
                documentId = 42L,
                transitionOrigin = origin(43L, TopLevelDestinationKey.Favorites)
            )
        )
    }

    @Test
    fun `route mapping uses typed top level destination keys`() {
        assertEquals(TopLevelDestinationKey.Home, topLevelDestinationKeyForRoute(Routes.DOCUMENTS))
        assertEquals(TopLevelDestinationKey.Folders, topLevelDestinationKeyForRoute(Routes.FOLDERS))
        assertEquals(TopLevelDestinationKey.Favorites, topLevelDestinationKeyForRoute(Routes.FAVORITES))
        assertEquals(TopLevelDestinationKey.Settings, topLevelDestinationKeyForRoute(Routes.SETTINGS))
        assertEquals(TopLevelDestinationKey.Unknown, topLevelDestinationKeyForRoute(Routes.DOCUMENT_REMINDERS))
        assertEquals(TopLevelDestinationKey.Unknown, topLevelDestinationKeyForRoute(null))
    }

    @Test
    fun `typed origin fallback maps to a safe top level route`() {
        assertEquals(Routes.DOCUMENTS, routeForTopLevelDestinationKey(TopLevelDestinationKey.Home))
        assertEquals(Routes.FOLDERS, routeForTopLevelDestinationKey(TopLevelDestinationKey.Folders))
        assertEquals(Routes.FAVORITES, routeForTopLevelDestinationKey(TopLevelDestinationKey.Favorites))
        assertEquals(Routes.SETTINGS, routeForTopLevelDestinationKey(TopLevelDestinationKey.Settings))
        assertEquals(Routes.DOCUMENTS, routeForTopLevelDestinationKey(TopLevelDestinationKey.Unknown))
    }

    private fun origin(
        documentId: Long,
        topLevelDestinationKey: TopLevelDestinationKey
    ) = DocumentTransitionOrigin(
        documentId = documentId,
        sourceBackStackEntry = sourceEntry(documentId),
        sourceItemKey = "document-$documentId",
        contentScale = ContentScale.Crop,
        topLevelDestinationKey = topLevelDestinationKey
    )

    private fun sourceEntry(documentId: Long): NavBackStackEntry {
        val lifecycle = mock<Lifecycle> {
            on { currentState } doReturn Lifecycle.State.CREATED
        }
        return mock {
            on { id } doReturn "document-source-$documentId"
            on { this.lifecycle } doReturn lifecycle
        }
    }
}
