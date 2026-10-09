package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentDetailTransitionTest {
    private val lists = listOf(
        Routes.DOCUMENTS,
        Routes.DOCUMENT_LIST,
        Routes.FOLDERS,
        Routes.FAVORITES,
        Routes.DOCUMENT_REMINDERS
    )
    private val motion = DocumentDetailMotion(reducedMotion = false, shiftPx = SHIFT_PX)
    private val reduced = DocumentDetailMotion(reducedMotion = true, shiftPx = SHIFT_PX)
    private val fade = tween<Float>(DocumentDetailTransitionMillis, easing = BeamMotion.easingStandard)
    private val slide = tween<IntOffset>(DocumentDetailTransitionMillis, easing = BeamMotion.easingStandard)
    private val backFade = tween<Float>(DocumentDetailBackMillis, easing = BeamMotion.easingAccelerate)
    private val backSlide = tween<IntOffset>(DocumentDetailBackMillis, easing = BeamMotion.easingAccelerate)

    @Test
    fun `every list surface moves Detail in and back out`() {
        lists.forEach { list ->
            assertTrue(list, isDocumentDetailListTransition(fromRoute = list, toRoute = Routes.DOCUMENT_DETAIL))
            assertTrue(list, isDocumentDetailListTransition(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = list))
        }
    }

    @Test
    fun `Detail arrives from the right while the list leaves to the left`() {
        lists.forEach { list ->
            assertEquals(
                list,
                fadeIn(fade) + slideIn(slide, HorizontalShift(SHIFT_PX)),
                documentDetailEnterFor(list, Routes.DOCUMENT_DETAIL, motion)
            )
            assertEquals(
                list,
                fadeOut(fade) + slideOut(slide, HorizontalShift(-SHIFT_PX)),
                documentDetailSourceExitFor(list, Routes.DOCUMENT_DETAIL, motion)
            )
        }
    }

    @Test
    fun `Back runs the same axis the other way, starting slowly`() {
        lists.forEach { list ->
            assertEquals(
                list,
                fadeOut(backFade) + slideOut(backSlide, HorizontalShift(SHIFT_PX)),
                documentDetailPopExitFor(Routes.DOCUMENT_DETAIL, list, motion)
            )
            assertEquals(
                list,
                fadeIn(backFade) + slideIn(backSlide, HorizontalShift(-SHIFT_PX)),
                documentDetailSourcePopEnterFor(Routes.DOCUMENT_DETAIL, list, motion)
            )
        }
    }

    @Test
    fun `the shift is forty dp at the screen density`() {
        assertEquals(120, DocumentDetailMotion.of(reducedMotion = false, density = Density(3f)).shiftPx)
        assertEquals(105, DocumentDetailMotion.of(reducedMotion = false, density = Density(2.625f)).shiftPx)
    }

    @Test
    fun `reduced motion makes both sides instant`() {
        assertEquals(EnterTransition.None, documentDetailEnterFor(Routes.DOCUMENTS, Routes.DOCUMENT_DETAIL, reduced))
        assertEquals(ExitTransition.None, documentDetailSourceExitFor(Routes.DOCUMENTS, Routes.DOCUMENT_DETAIL, reduced))
        assertEquals(ExitTransition.None, documentDetailPopExitFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENTS, reduced))
        assertEquals(EnterTransition.None, documentDetailSourcePopEnterFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENTS, reduced))
    }

    @Test
    fun `a signed copy replacing its original keeps the previous motion`() {
        assertFalse(
            isDocumentDetailListTransition(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = Routes.DOCUMENT_DETAIL)
        )
        assertEquals(
            EnterTransition.None,
            documentDetailEnterFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENT_DETAIL, motion)
        )
        assertEquals(
            fadeOut(animationSpec = tween(DocumentDetailExitFadeMillis)),
            documentDetailPopExitFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENT_DETAIL, motion)
        )
    }

    @Test
    fun `other screens around Detail keep their previous motion`() {
        listOf(Routes.PAYWALL, Routes.SETTINGS, Routes.POST_SCAN_REVIEW, null).forEach { other ->
            assertFalse("$other", isDocumentDetailListTransition(fromRoute = other, toRoute = Routes.DOCUMENT_DETAIL))
            assertFalse("$other", isDocumentDetailListTransition(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = other))
            assertNull("$other", documentDetailSourceExitFor(Routes.DOCUMENT_DETAIL, other, motion))
        }
    }

    @Test
    fun `list to list navigation is not the Detail transition`() {
        assertFalse(isDocumentDetailListTransition(fromRoute = Routes.DOCUMENTS, toRoute = Routes.FOLDERS))
        assertNull(documentDetailSourceExitFor(Routes.DOCUMENTS, Routes.FOLDERS, motion))
    }
}

private const val SHIFT_PX = 120
