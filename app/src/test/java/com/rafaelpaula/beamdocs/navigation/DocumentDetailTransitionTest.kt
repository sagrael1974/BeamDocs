package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
    private val opening = tween<Float>(BeamMotion.durationScreenTransition, easing = BeamMotion.easingDecelerate)
    private val closing = tween<Float>(BeamMotion.durationScreenTransition, easing = BeamMotion.easingAccelerate)

    @Test
    fun `every list surface crossfades Detail in and back out`() {
        lists.forEach { list ->
            assertTrue(list, isDocumentDetailCrossfade(fromRoute = list, toRoute = Routes.DOCUMENT_DETAIL))
            assertTrue(list, isDocumentDetailCrossfade(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = list))
        }
    }

    @Test
    fun `Detail fades in from a slight zoom while the list fades out in place`() {
        lists.forEach { list ->
            assertEquals(
                list,
                fadeIn(opening) + scaleIn(tween(BeamMotion.durationScreenTransition, easing = BeamMotion.easingDecelerate), initialScale = DocumentDetailCrossfadeScale),
                documentDetailEnterFor(list, Routes.DOCUMENT_DETAIL, reducedMotion = false)
            )
            assertEquals(list, fadeOut(opening), documentDetailSourceExitFor(list, Routes.DOCUMENT_DETAIL, reducedMotion = false))
        }
    }

    @Test
    fun `Back runs the crossfade in reverse`() {
        lists.forEach { list ->
            assertEquals(
                list,
                fadeOut(closing) + scaleOut(tween(BeamMotion.durationScreenTransition, easing = BeamMotion.easingAccelerate), targetScale = DocumentDetailCrossfadeScale),
                documentDetailPopExitFor(Routes.DOCUMENT_DETAIL, list, reducedMotion = false)
            )
            assertEquals(list, fadeIn(closing), documentDetailSourcePopEnterFor(Routes.DOCUMENT_DETAIL, list, reducedMotion = false))
        }
    }

    @Test
    fun `reduced motion makes both sides instant`() {
        assertEquals(EnterTransition.None, documentDetailEnterFor(Routes.DOCUMENTS, Routes.DOCUMENT_DETAIL, reducedMotion = true))
        assertEquals(ExitTransition.None, documentDetailSourceExitFor(Routes.DOCUMENTS, Routes.DOCUMENT_DETAIL, reducedMotion = true))
        assertEquals(ExitTransition.None, documentDetailPopExitFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENTS, reducedMotion = true))
        assertEquals(EnterTransition.None, documentDetailSourcePopEnterFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENTS, reducedMotion = true))
    }

    @Test
    fun `a signed copy replacing its original keeps the previous motion`() {
        assertFalse(
            isDocumentDetailCrossfade(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = Routes.DOCUMENT_DETAIL)
        )
        assertEquals(
            EnterTransition.None,
            documentDetailEnterFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENT_DETAIL, reducedMotion = false)
        )
        assertEquals(
            fadeOut(animationSpec = tween(DocumentDetailExitFadeMillis)),
            documentDetailPopExitFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENT_DETAIL, reducedMotion = false)
        )
    }

    @Test
    fun `other screens around Detail keep their previous motion`() {
        listOf(Routes.PAYWALL, Routes.SETTINGS, Routes.POST_SCAN_REVIEW, null).forEach { other ->
            assertFalse("$other", isDocumentDetailCrossfade(fromRoute = other, toRoute = Routes.DOCUMENT_DETAIL))
            assertFalse("$other", isDocumentDetailCrossfade(fromRoute = Routes.DOCUMENT_DETAIL, toRoute = other))
            assertNull("$other", documentDetailSourceExitFor(Routes.DOCUMENT_DETAIL, other, reducedMotion = false))
        }
    }

    @Test
    fun `list to list navigation is not the Detail crossfade`() {
        assertFalse(isDocumentDetailCrossfade(fromRoute = Routes.DOCUMENTS, toRoute = Routes.FOLDERS))
        assertNull(documentDetailSourceExitFor(Routes.DOCUMENTS, Routes.FOLDERS, reducedMotion = false))
    }
}
