package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShellPageTransitionTest {
    private val tabs = listOf(Routes.DOCUMENTS, Routes.FOLDERS, Routes.FAVORITES, Routes.SETTINGS)
    private val lists = listOf(Routes.DOCUMENT_LIST, Routes.DOCUMENT_REMINDERS)
    private val pages = tabs + lists
    private val settingsSubpages = listOf(Routes.SETTINGS_PRIVACY, Routes.SETTINGS_BACKUP, Routes.SETTINGS_SIGNATURE)
    private val listRoutes = DocumentDetailListRoutes.toList()
    private val motion = DocumentDetailMotion(reducedMotion = false, shiftPx = 120)
    private val reduced = DocumentDetailMotion(reducedMotion = true, shiftPx = 120)
    private val crossfadeIn = fadeIn(tween(220, easing = BeamMotion.easingStandard))
    private val crossfadeOut = fadeOut(tween(120, easing = BeamMotion.easingStandard))

    @Test
    fun `every tab switch and drill-down resolves to the shared crossfade, both ways`() {
        pages.forEach { from ->
            pages.forEach { to ->
                val pair = "$from -> $to"
                assertEquals(pair, crossfadeIn, shellPageEnterFor(from, to, reducedMotion = false))
                assertEquals(pair, crossfadeOut, shellPageExitFor(from, to, reducedMotion = false))
            }
        }
    }

    @Test
    fun `a list route's own side towards another page is the same crossfade`() {
        listRoutes.forEach { list ->
            pages.forEach { other ->
                assertEquals("$list -> $other", crossfadeOut, listPageExitFor(list, other, motion))
                assertEquals("$other -> $list", crossfadeIn, listPagePopEnterFor(other, list, motion))
            }
        }
    }

    @Test
    fun `reduced motion makes every page change instant`() {
        pages.forEach { from ->
            pages.forEach { to ->
                assertEquals(EnterTransition.None, shellPageEnterFor(from, to, reducedMotion = true))
                assertEquals(ExitTransition.None, shellPageExitFor(from, to, reducedMotion = true))
                if (from in listRoutes) assertEquals(ExitTransition.None, listPageExitFor(from, to, reduced))
                if (to in listRoutes) assertEquals(EnterTransition.None, listPagePopEnterFor(from, to, reduced))
            }
        }
    }

    @Test
    fun `Detail keeps its own pair`() {
        listRoutes.forEach { list ->
            assertEquals(
                list,
                documentDetailSourceExitFor(list, Routes.DOCUMENT_DETAIL, motion),
                listPageExitFor(list, Routes.DOCUMENT_DETAIL, motion)
            )
            assertEquals(
                list,
                documentDetailSourcePopEnterFor(Routes.DOCUMENT_DETAIL, list, motion),
                listPagePopEnterFor(Routes.DOCUMENT_DETAIL, list, motion)
            )
        }
        assertNull(shellPageEnterFor(Routes.DOCUMENTS, Routes.DOCUMENT_DETAIL, reducedMotion = false))
        assertNull(shellPageExitFor(Routes.DOCUMENT_DETAIL, Routes.DOCUMENTS, reducedMotion = false))
    }

    @Test
    fun `routes outside the shell pages keep the navigation host's default`() {
        listOf(Routes.PAYWALL, Routes.FREE_PRO_INFO, Routes.WELCOME_VALUE, null).forEach { other ->
            pages.forEach { page ->
                assertNull("$page -> $other", shellPageEnterFor(page, other, reducedMotion = false))
                assertNull("$other -> $page", shellPageExitFor(other, page, reducedMotion = false))
            }
        }
        assertNull(listPageExitFor(Routes.DOCUMENTS, Routes.SETTINGS_PRIVACY, motion))
    }

    @Test
    fun `Settings into its own sub-screens and back is the same crossfade`() {
        settingsSubpages.forEach { subpage ->
            listOf(Routes.SETTINGS to subpage, subpage to Routes.SETTINGS).forEach { (from, to) ->
                val pair = "$from -> $to"
                assertEquals(pair, crossfadeIn, shellPageEnterFor(from, to, reducedMotion = false))
                assertEquals(pair, crossfadeOut, shellPageExitFor(from, to, reducedMotion = false))
                assertEquals(pair, EnterTransition.None, shellPageEnterFor(from, to, reducedMotion = true))
                assertEquals(pair, ExitTransition.None, shellPageExitFor(from, to, reducedMotion = true))
            }
        }
    }

    @Test
    fun `a Settings sub-screen is a page change only towards Settings`() {
        settingsSubpages.forEach { subpage ->
            (pages - Routes.SETTINGS + settingsSubpages + Routes.PAYWALL).forEach { other ->
                assertNull("$subpage -> $other", shellPageEnterFor(subpage, other, reducedMotion = false))
                assertNull("$other -> $subpage", shellPageExitFor(other, subpage, reducedMotion = false))
            }
        }
    }
}
