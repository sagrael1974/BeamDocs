package com.rafaelpaula.beamdocs.benchmark

import android.graphics.Point
import android.os.SystemClock
import android.os.Trace
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val CARD_TAG = "home_recent_document_card"
private const val ENTRY_WINDOW_MS = 350L
private const val SETTLE_MS = 1_500L
private const val TIMEOUT_MS = 10_000L
internal const val ENTRY_TRACE_SECTION = "DetailEntry.ClickWindow"

/** Home -> Detail only. Launch, warm-up and Back stay outside the measured window. */
@LargeTest
@RunWith(AndroidJUnit4::class)
class DetailEntryWarmBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private val configurator = Configurator.getInstance()
    private var originalIdleTimeout = 0L

    @Before
    fun disableImplicitIdleWait() {
        originalIdleTimeout = configurator.waitForIdleTimeout
        configurator.setWaitForIdleTimeout(0L)
    }

    @After
    fun restoreIdleWait() {
        configurator.setWaitForIdleTimeout(originalIdleTimeout)
    }

    @Test
    fun openFirstHomeDocument_warm_blockA() = measureWarmEntries()

    @Test
    fun openFirstHomeDocument_warm_blockB() = measureWarmEntries()

    private fun measureWarmEntries() {
        var target = Point()
        var needsBack = false
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(),
            // This measures a navigation interaction, not Activity startup.
            startupMode = null,
            iterations = 25,
            setupBlock = {
                if (needsBack) device.pressBack()
                // Match the existing harness: the device cannot confirm launch via gfxinfo.
                device.executeShellCommand("am start -W -f 0x10008000 -n $TARGET_PACKAGE/.MainActivity")
                awaitHomeAndSettle()
                device.openFirstHomeDocument()
                check(device.wait(Until.gone(By.res(CARD_TAG)), TIMEOUT_MS)) {
                    "Home did not leave after the warm-up tap."
                }
                // A fixed dwell warms this fixture; it is not a page-ready metric.
                SystemClock.sleep(SETTLE_MS)
                device.pressBack()
                awaitHomeAndSettle()
                val card = device.findObject(By.res(CARD_TAG))
                    ?: error("Seed Home with a saved PDF before benchmarking.")
                target = card.visibleCenter
            }
        ) {
            Trace.beginSection(ENTRY_TRACE_SECTION)
            try {
                val startedAt = SystemClock.uptimeMillis()
                check(device.click(target.x, target.y)) { "Entry tap injection failed." }
                val remaining = ENTRY_WINDOW_MS - (SystemClock.uptimeMillis() - startedAt)
                check(remaining > 0L) { "Tap injection exceeded the entry window." }
                SystemClock.sleep(remaining)
                needsBack = true
            } finally {
                Trace.endSection()
            }
        }
        // Macrobenchmark stops the target process on completion. Relaunch outside measurement.
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            .executeShellCommand("am start -W -f 0x10008000 -n $TARGET_PACKAGE/.MainActivity")
        awaitHomeAndSettle()
    }

    private fun awaitHomeAndSettle() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        check(device.wait(Until.hasObject(By.res(CARD_TAG)), TIMEOUT_MS)) {
            "Home fixture is unavailable (check App Lock, onboarding and saved documents)."
        }
        SystemClock.sleep(SETTLE_MS)
    }
}
