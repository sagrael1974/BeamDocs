package com.rafaelpaula.beamdocs.core.ui.debug

import org.junit.Assert.assertEquals
import org.junit.Test

/** The probe reports what the screen shows per change, from the start of `onCreate`. */
class StartupStateRecorderTest {

    private val recorder = StartupStateRecorder(startedAtMillis = 1_000L)

    @Test
    fun todaysColdStartReadsAsBlankShellFakeEmptyStartThenTheList() {
        recorder.enter(StartupSurface.SHELL_BLANK, atMillis = 1_138L)
        recorder.leave(StartupSurface.SHELL_BLANK, atMillis = 1_245L)
        recorder.enter(StartupSurface.HOME_EMPTY_WELCOME, atMillis = 1_395L)
        recorder.leave(StartupSurface.HOME_EMPTY_WELCOME, atMillis = 1_435L)
        recorder.enter(StartupSurface.HOME_CONTENT, atMillis = 1_435L)
        recorder.card(key = 1L, hasThumbnail = true, thumbnailUri = null, atMillis = 1_436L)
        recorder.card(key = 2L, hasThumbnail = false, thumbnailUri = null, atMillis = 1_436L)
        recorder.card(key = 1L, hasThumbnail = true, thumbnailUri = "a", atMillis = 1_600L)
        recorder.imageSettled("a", atMillis = 1_656L)

        assertEquals(
            "+138 shell-blank | +245 nav-other | +395 home-empty-welcome | " +
                "+435 home-content-placeholders(open=0/0) | +436 home-content-placeholders(open=1/2) | +656 home-content-settled(cards=2) | " +
                "+138 chrome-rest",
            recorder.summary().reorderChromeLast()
        )
    }

    @Test
    fun oneApplyOfTheCompositionKeepsOnlyItsResult() {
        recorder.enter(StartupSurface.SHELL_BLANK, atMillis = 1_100L)
        recorder.leave(StartupSurface.SHELL_BLANK, atMillis = 1_200L)
        recorder.enter(StartupSurface.HOME_LOADING, atMillis = 1_200L)

        assertEquals("+100 shell-blank | +200 home-loading", recorder.screenEntries())
    }

    @Test
    fun theLatestSurfaceStillComposedIsTheScreenDuringACrossfade() {
        recorder.enter(StartupSurface.HOME_LOADING, atMillis = 1_010L)
        recorder.enter(StartupSurface.HOME_CONTENT, atMillis = 1_020L)
        recorder.leave(StartupSurface.HOME_LOADING, atMillis = 1_240L)

        assertEquals("+10 home-loading | +20 home-content-placeholders(open=0/0)", recorder.screenEntries())
    }

    @Test
    fun aFailedImageSettlesItsCardAndAGoneCardNoLongerCounts() {
        recorder.enter(StartupSurface.HOME_CONTENT, atMillis = 1_010L)
        recorder.card(key = 1L, hasThumbnail = true, thumbnailUri = "a", atMillis = 1_011L)
        recorder.card(key = 2L, hasThumbnail = true, thumbnailUri = null, atMillis = 1_012L)
        recorder.imageSettled("a", atMillis = 1_020L)
        recorder.cardGone(key = 2L, atMillis = 1_030L)

        assertEquals(
            "+10 home-content-placeholders(open=0/0) | +11 home-content-placeholders(open=1/1) | " +
                "+12 home-content-placeholders(open=2/2) | +20 home-content-placeholders(open=1/2) | " +
                "+30 home-content-settled(cards=1)",
            recorder.screenEntries()
        )
    }

    @Test
    fun chromeListsEveryRunningAnimationOnceUntilAllStop() {
        val tabs = Any()
        val firstFade = Any()
        val secondFade = Any()
        recorder.animation(tabs, StartupAnimation.TABS, running = true, atMillis = 1_400L)
        recorder.animation(firstFade, StartupAnimation.CONTENT_FADE, running = true, atMillis = 1_401L)
        recorder.animation(secondFade, StartupAnimation.CONTENT_FADE, running = true, atMillis = 1_402L)
        recorder.animation(tabs, StartupAnimation.TABS, running = false, atMillis = 1_500L)
        recorder.animation(firstFade, StartupAnimation.CONTENT_FADE, running = false, atMillis = 1_600L)
        recorder.animation(secondFade, StartupAnimation.CONTENT_FADE, running = false, atMillis = 1_620L)

        assertEquals(
            "+400 chrome-animating(tabs) | +401 chrome-animating(tabs,content-fade) | " +
                "+500 chrome-animating(content-fade) | +620 chrome-rest",
            recorder.chromeEntries()
        )
    }

    @Test
    fun theRevealIsItsOwnEntryBetweenWhatWasHiddenAndWhatIsShown() {
        recorder.enter(StartupSurface.HOME_LOADING, atMillis = 1_350L)
        recorder.leave(StartupSurface.HOME_LOADING, atMillis = 1_560L)
        recorder.enter(StartupSurface.HOME_CONTENT, atMillis = 1_560L)
        recorder.reveal("READY", atMillis = 1_560L)
        recorder.card(key = 1L, hasThumbnail = false, thumbnailUri = null, atMillis = 1_561L)

        assertEquals(
            "+350 home-loading | +560 home-content-placeholders(open=0/0) | +560 reveal(READY) | " +
                "+561 home-content-settled(cards=1)",
            recorder.screenEntries()
        )
    }

    private fun StartupStateRecorder.screenEntries(): String =
        summary().split(" | ").filterNot { it.contains("chrome-") }.joinToString(" | ")

    private fun StartupStateRecorder.chromeEntries(): String =
        summary().split(" | ").filter { it.contains("chrome-") }.joinToString(" | ")

    private fun String.reorderChromeLast(): String {
        val parts = split(" | ")
        return (parts.filterNot { it.contains("chrome-") } + parts.filter { it.contains("chrome-") })
            .joinToString(" | ")
    }
}
