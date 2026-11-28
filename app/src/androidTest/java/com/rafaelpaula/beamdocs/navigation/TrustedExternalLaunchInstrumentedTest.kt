package com.rafaelpaula.beamdocs.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The three external starts that carry the App Lock trusted-external marker, driven through
 * their production functions with a [ContextWrapper] that scripts each `startActivity`.
 * The marker must be armed exactly once after a start that returned, and never when no start
 * happened: an armed marker makes the next real background skip the lock and the cache clearing.
 * Runs on a device because [Intent] and [ActivityNotFoundException] are stubs on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class TrustedExternalLaunchInstrumentedTest {

    private val calls = mutableListOf<String>()
    private val marker: () -> Unit = { calls += MARKER }

    // AC1 privacy policy

    @Test
    fun privacyPolicyStartedArmsTheMarkerOnceAfterTheStart() {
        launchPrivacyPolicy(scriptedContext(SUCCESS), marker)

        assertEquals(listOf(WEB, MARKER), calls)
    }

    @Test
    fun privacyPolicyWithoutBrowserPropagatesTheSameFailureAndArmsNothing() {
        val failure = ActivityNotFoundException("synthetic: no browser")

        assertThrowsSame(failure) { launchPrivacyPolicy(scriptedContext(failure), marker) }
        assertEquals(listOf(WEB), calls)
    }

    @Test
    fun privacyPolicyOtherFailurePropagatesTheSameFailureAndArmsNothing() {
        val failure = IllegalStateException("synthetic start failure")

        assertThrowsSame(failure) { launchPrivacyPolicy(scriptedContext(failure), marker) }
        assertEquals(listOf(WEB), calls)
    }

    // AC2 store listing

    @Test
    fun storeListingMarketStartedArmsOnceAndNeverTriesTheWebPage() {
        launchStoreListing(scriptedContext(SUCCESS), marker)

        assertEquals(listOf(MARKET, MARKER), calls)
    }

    @Test
    fun storeListingWebFallbackStartedArmsOnceAfterTheSecondStart() {
        launchStoreListing(
            scriptedContext(ActivityNotFoundException("synthetic: no store"), SUCCESS),
            marker
        )

        assertEquals(listOf(MARKET, WEB, MARKER), calls)
    }

    @Test
    fun storeListingWithNeitherHandlerPropagatesTheWebFailureAndArmsNothing() {
        val webFailure = ActivityNotFoundException("synthetic: no browser")

        assertThrowsSame(webFailure) {
            launchStoreListing(
                scriptedContext(ActivityNotFoundException("synthetic: no store"), webFailure),
                marker
            )
        }
        assertEquals(listOf(MARKET, WEB), calls)
    }

    @Test
    fun storeListingWebStartOtherFailurePropagatesAndArmsNothing() {
        val webFailure = IllegalStateException("synthetic web start failure")

        assertThrowsSame(webFailure) {
            launchStoreListing(
                scriptedContext(ActivityNotFoundException("synthetic: no store"), webFailure),
                marker
            )
        }
        assertEquals(listOf(MARKET, WEB), calls)
    }

    @Test
    fun storeListingMarketOtherFailurePropagatesWithoutFallbackAndArmsNothing() {
        val failure = IllegalStateException("synthetic market start failure")

        assertThrowsSame(failure) { launchStoreListing(scriptedContext(failure), marker) }
        assertEquals(listOf(MARKET), calls)
    }

    // AC3 reminder notification settings (D1 is API 34, so the channel and app screens exist)

    @Test
    fun reminderChannelOffStartsTheChannelFirstAndArmsOnceAfterIt() {
        launchReminderNotificationSettings(
            scriptedContext(SUCCESS),
            ReminderNotificationState.ChannelOff,
            marker
        )

        assertEquals(listOf(CHANNEL, MARKER), calls)
    }

    @Test
    fun reminderChannelMissingFallsBackToAppNotificationsAndArmsOnceAfterIt() {
        launchReminderNotificationSettings(
            scriptedContext(ActivityNotFoundException("synthetic: no channel screen"), SUCCESS),
            ReminderNotificationState.ChannelOff,
            marker
        )

        assertEquals(listOf(CHANNEL, APP_NOTIFICATIONS, MARKER), calls)
    }

    @Test
    fun reminderWithNoResolvingScreenReturnsNormallyAndArmsNothing() {
        launchReminderNotificationSettings(
            scriptedContext(
                ActivityNotFoundException("synthetic: no app notification screen"),
                ActivityNotFoundException("synthetic: no app details screen")
            ),
            ReminderNotificationState.AppNotificationsOff,
            marker
        )

        assertEquals(listOf(APP_NOTIFICATIONS, APP_DETAILS), calls)
    }

    @Test
    fun reminderOtherFailurePropagatesWithoutFurtherCandidatesAndArmsNothing() {
        val failure = IllegalStateException("synthetic settings start failure")

        assertThrowsSame(failure) {
            launchReminderNotificationSettings(
                scriptedContext(failure),
                ReminderNotificationState.AppNotificationsOff,
                marker
            )
        }
        assertEquals(listOf(APP_NOTIFICATIONS), calls)
    }

    /**
     * A context whose n-th `startActivity` records the started screen and then applies the
     * n-th outcome: [SUCCESS] returns, a [Throwable] is thrown. A start beyond the script fails
     * the test, so an extra fallback attempt cannot pass unnoticed.
     */
    private fun scriptedContext(vararg outcomes: Any): Context {
        val remaining = ArrayDeque(outcomes.toList())
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        return object : ContextWrapper(base) {
            override fun startActivity(intent: Intent) {
                calls += screenOf(intent)
                val outcome = remaining.removeFirstOrNull() ?: error("Unexpected start ${screenOf(intent)}")
                if (outcome is Throwable) throw outcome
            }
        }
    }

    private fun screenOf(intent: Intent): String = when (intent.action) {
        Intent.ACTION_VIEW -> when (intent.data?.scheme) {
            "market" -> MARKET
            "https" -> WEB
            else -> "view:${intent.data?.scheme}"
        }
        Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS -> CHANNEL
        Settings.ACTION_APP_NOTIFICATION_SETTINGS -> APP_NOTIFICATIONS
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS -> APP_DETAILS
        else -> "other:${intent.action}"
    }

    private fun assertThrowsSame(expected: Throwable, block: () -> Unit) {
        try {
            block()
        } catch (thrown: Throwable) {
            assertSame(expected, thrown)
            return
        }
        fail("Expected ${expected.javaClass.simpleName} to propagate")
    }

    private companion object {
        val SUCCESS = Any()
        const val MARKER = "marker"
        const val WEB = "start:web"
        const val MARKET = "start:market"
        const val CHANNEL = "start:channel"
        const val APP_NOTIFICATIONS = "start:app-notifications"
        const val APP_DETAILS = "start:app-details"
    }
}
