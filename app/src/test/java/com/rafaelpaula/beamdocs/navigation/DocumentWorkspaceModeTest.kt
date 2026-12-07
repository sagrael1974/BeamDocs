package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Test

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
                transitionOrigin = origin(43L, TopLevelDestinationKey.DueDates)
            )
        )
    }

    @Test
    fun `route mapping uses typed top level destination keys`() {
        assertEquals(TopLevelDestinationKey.Home, topLevelDestinationKeyForRoute(Routes.DOCUMENTS))
        assertEquals(TopLevelDestinationKey.Folders, topLevelDestinationKeyForRoute(Routes.FOLDERS))
        assertEquals(TopLevelDestinationKey.DueDates, topLevelDestinationKeyForRoute(Routes.DUE_DATES))
        assertEquals(TopLevelDestinationKey.Settings, topLevelDestinationKeyForRoute(Routes.SETTINGS))
        assertEquals(TopLevelDestinationKey.Unknown, topLevelDestinationKeyForRoute(Routes.DOCUMENT_LIST))
        assertEquals(TopLevelDestinationKey.Unknown, topLevelDestinationKeyForRoute("favorites"))
        assertEquals(TopLevelDestinationKey.Unknown, topLevelDestinationKeyForRoute(null))
    }

    @Test
    fun `typed origin fallback maps to a safe top level route`() {
        assertEquals(Routes.DOCUMENTS, routeForTopLevelDestinationKey(TopLevelDestinationKey.Home))
        assertEquals(Routes.FOLDERS, routeForTopLevelDestinationKey(TopLevelDestinationKey.Folders))
        assertEquals(Routes.DUE_DATES, routeForTopLevelDestinationKey(TopLevelDestinationKey.DueDates))
        assertEquals(Routes.SETTINGS, routeForTopLevelDestinationKey(TopLevelDestinationKey.Settings))
        assertEquals(Routes.DOCUMENTS, routeForTopLevelDestinationKey(TopLevelDestinationKey.Unknown))
    }

    private fun origin(
        documentId: Long,
        topLevelDestinationKey: TopLevelDestinationKey
    ) = DocumentTransitionOrigin(
        documentId = documentId,
        topLevelDestinationKey = topLevelDestinationKey
    )
}
