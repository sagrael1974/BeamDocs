package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.applock.AppLockGate
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.xmlpull.v1.XmlPullParser

/**
 * The production [AppLockGate] in a window of a chosen size, text size, language, state and theme,
 * and the probes its instrumented tests share. The gate brings its own theme, so nothing here wraps
 * it in one.
 */
abstract class AppLockGateWindowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var cell by mutableStateOf(ShellConfig(width = WIDTH))
    protected var heightOverride by mutableStateOf<Dp?>(null)
    protected var mode by mutableStateOf(AppLockGateMode.Unlock)
    protected var promptPending by mutableStateOf(false)
    protected var theme by mutableStateOf(ThemeMode.LIGHT)
    protected var unlockClicks = 0
    protected var setDeviceLockClicks = 0

    /** The shell's Redesign B as the gate should read it, resolved beside the gate for [theme]. */
    protected lateinit var expectedColors: BeamPalette
    protected lateinit var expectedType: Typography

    protected fun gateBounds(): Rect = node(hasTestTag(GATE)).unclippedBounds()

    protected fun SemanticsNode.unclippedBounds(): Rect = Rect(positionInRoot, size.toSize())

    protected fun showGate(width: Dp = WIDTH, height: Dp = HEIGHT, dpi: Int? = null) = composeRule.setContent {
        val base = LocalContext.current
        val context = remember(base, cell) { configuredContext(base.atDensity(dpi), cell) }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides context.resources.configuration,
            LocalDensity provides Density(context)
        ) {
            ScannerAppTheme(themeMode = theme) {
                ShellTheme {
                    expectedColors = BeamColors.current
                    expectedType = MaterialTheme.typography
                }
                Box(Modifier.fillMaxSize().wrapContentSize(Alignment.TopStart, unbounded = true)) {
                    Box(Modifier.size(width, heightOverride ?: height).testTag(GATE)) {
                        AppLockGate(
                            isLocked = true,
                            mode = mode,
                            authenticationPromptPending = promptPending,
                            onUnlockClick = { unlockClicks++ },
                            onSetDeviceLockClick = { setDeviceLockClicks++ }
                        )
                    }
                }
            }
        }
    }

    private fun Context.atDensity(dpi: Int?): Context = if (dpi == null) this else {
        createConfigurationContext(Configuration(resources.configuration).apply { densityDpi = dpi })
    }

    protected fun forEachCell(
        languages: List<String> = listOf("pl", "de"),
        scales: List<Float> = listOf(1f, 1.5f, 2f),
        check: (String) -> Unit
    ) {
        languages.forEach { language ->
            scales.forEach { scale ->
                AppLockGateMode.entries.forEach { state ->
                    composeRule.runOnIdle {
                        cell = ShellConfig(width = WIDTH, fontScale = scale, locale = Locale.forLanguageTag(language))
                        mode = state
                    }
                    composeRule.waitForIdle()
                    check("$language x$scale $state")
                }
            }
        }
    }

    /** Every language the app offers, from its own `locales_config`, so a new one is checked too. */
    protected fun appLanguages(): List<String> {
        val parser = composeRule.activity.resources.getXml(R.xml.locales_config)
        val languages = generateSequence { parser.next() }.takeWhile { it != XmlPullParser.END_DOCUMENT }
            .filter { it == XmlPullParser.START_TAG && parser.name == "locale" }
            .map { parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name") }
            .toList()
        assertTrue("languages of the app: $languages", "en" in languages && "nl" in languages)
        return languages
    }

    /** Words that a line end cuts in two. */
    protected fun SemanticsNode.brokenWords(text: String): List<String> {
        val layout = textLayout()
        return (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
            .filterNot { text[it - 1].isWhitespace() || text[it].isWhitespace() }
            .map { end -> text.substring(text.lastIndexOf(' ', end - 1) + 1).substringBefore(' ') }
    }

    /** Title, body and button label of the current cell, in the cell's language. */
    protected fun gateTexts(): List<String> {
        val context = configuredContext(composeRule.activity, cell)
        val (body, action) = when (mode) {
            AppLockGateMode.Unlock ->
                CoreUiR.string.app_lock_locked_body to CoreUiR.string.app_lock_unlock_action
            AppLockGateMode.DeviceLockRequired ->
                CoreUiR.string.app_lock_device_lock_required to CoreUiR.string.app_lock_set_device_lock_action
        }
        return listOf(CoreUiR.string.app_lock_locked_title, body, action).map(context::getString)
    }

    protected fun buttonNode(): SemanticsNode {
        val (title, _, action) = gateTexts()
        val nodes = composeRule.onAllNodes(hasText(action) and hasClickAction() and !hasText(title))
            .fetchSemanticsNodes()
        assertEquals("one button \"$action\"", 1, nodes.size)
        return nodes.single()
    }

    protected fun node(matcher: SemanticsMatcher): SemanticsNode {
        val nodes = composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("one ${matcher.description}", 1, nodes.size)
        return nodes.single()
    }

    protected fun Rect.holds(inner: Rect): Boolean = inflate(1f).let {
        inner.left >= it.left && inner.top >= it.top && inner.right <= it.right && inner.bottom <= it.bottom
    }

    protected fun PixelMap.strongestContrast(bounds: Rect, background: Float): Float {
        var strongest = 1f
        for (y in bounds.top.toInt() until min(bounds.bottom.toInt(), height)) {
            for (x in bounds.left.toInt() until min(bounds.right.toInt(), width)) {
                strongest = max(strongest, contrast(this[x, y].luminance(), background))
            }
        }
        return strongest
    }

    protected fun contrast(one: Float, other: Float): Float =
        (max(one, other) + 0.05f) / (min(one, other) + 0.05f)

    protected companion object {
        const val GATE = "gate_window"
        const val BASE_DPI = 160f
        val WIDTH = 360.dp
        val HEIGHT = 640.dp
    }
}
