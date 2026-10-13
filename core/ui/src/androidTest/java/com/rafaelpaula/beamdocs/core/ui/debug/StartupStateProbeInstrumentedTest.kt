package com.rafaelpaula.beamdocs.core.ui.debug

import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The probe's hooks see what they claim through real Compose effects: a surface entering
 * composition, and an animation while it runs. A start that records no animation is only evidence
 * if the hook would have recorded one.
 */
@RunWith(AndroidJUnit4::class)
class StartupStateProbeInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun surfacesAndRunningAnimationsReachTheRecord() {
        var shown by mutableStateOf(false)
        StartupStateProbe.begin(savedState = false)
        composeRule.setContent {
            StartupProbeSurface(StartupSurface.HOME_CONTENT)
            val alpha by animateFloatAsState(
                targetValue = if (shown) 1f else 0f,
                animationSpec = tween(durationMillis = 300),
                label = "probeTabs"
            )
            StartupProbeAnimation(StartupAnimation.TABS) { alpha > 0f && alpha < 1f }
            AnimatedVisibility(visible = shown, enter = fadeIn(tween(durationMillis = 300))) {
                StartupProbeAnimation(StartupAnimation.SCAN) { transition.isRunning }
                Box(Modifier.size(8.dp))
            }
        }
        composeRule.waitForIdle()
        shown = true
        composeRule.waitForIdle()

        val summary = StartupStateProbe.currentSummary().orEmpty()
        assertTrue(summary, summary.contains("home-content-placeholders(open=0/0)"))
        assertTrue(summary, summary.contains("chrome-animating(tabs,scan)"))
        assertTrue(summary, summary.trimEnd().endsWith("chrome-rest"))
    }
}
