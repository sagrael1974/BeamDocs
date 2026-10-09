package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailBackOnReleaseTest {

    @Test
    fun `Back onto every list surface waits for release`() {
        DocumentDetailListRoutes.forEach { list -> assertTrue(list, detailBackCommitsOnRelease(list)) }
    }

    @Test
    fun `Back anywhere else keeps the navigation host's own Back`() {
        listOf(Routes.DOCUMENT_DETAIL, Routes.POST_SCAN_REVIEW, Routes.SETTINGS, null).forEach { other ->
            assertFalse("$other", detailBackCommitsOnRelease(other))
        }
    }
}
