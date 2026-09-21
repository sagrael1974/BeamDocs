package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentDetailTransitionTest {
    @Test
    fun `every list surface slides Detail in and back out`() {
        val lists = listOf(
            Routes.DOCUMENTS,
            Routes.DOCUMENT_LIST,
            Routes.FOLDERS,
            Routes.FAVORITES,
            Routes.DOCUMENT_REMINDERS
        )
        lists.forEach { list ->
            assertTrue(list, isDocumentDetailSlide(fromRoute = list, toRoute = Routes.DOCUMENT_DETAIL))
            assertTrue(list, isDocumentDetailSlide(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = list))
        }
    }

    @Test
    fun `a signed copy replacing its original keeps the previous motion`() {
        assertFalse(
            isDocumentDetailSlide(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = Routes.DOCUMENT_DETAIL)
        )
    }

    @Test
    fun `other screens around Detail keep their previous motion`() {
        listOf(Routes.PAYWALL, Routes.SETTINGS, Routes.POST_SCAN_REVIEW, null).forEach { other ->
            assertFalse("$other", isDocumentDetailSlide(fromRoute = other, toRoute = Routes.DOCUMENT_DETAIL))
            assertFalse("$other", isDocumentDetailSlide(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = other))
        }
    }

    @Test
    fun `list to list navigation is not the Detail slide`() {
        assertFalse(isDocumentDetailSlide(fromRoute = Routes.DOCUMENTS, toRoute = Routes.FOLDERS))
    }
}
