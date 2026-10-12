package com.rafaelpaula.beamdocs.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.Metric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.TraceMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.perfetto.ExperimentalPerfettoTraceProcessorApi
import androidx.benchmark.perfetto.PerfettoTraceProcessor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Long enough for Start's first-screen thumbnails to settle inside the trace. */
private const val SETTLE_MS = 1_500L
private const val ITERATIONS = 15

/**
 * Cold start to a settled Start. Two series, so their difference gives the noise floor. Beside the
 * system's startup timing it reads the startup probe's trace sections (`StartupStateProbe` in
 * `:core:ui`), which a release build opens only while a trace records.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class ColdStartBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStart_seriesA() = measureColdStarts()

    @Test
    fun coldStart_seriesB() = measureColdStarts()

    @OptIn(ExperimentalMetricApi::class)
    private fun measureColdStarts() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric(), StartupProbeMetric()),
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.COLD,
        iterations = ITERATIONS,
        setupBlock = { pressHome() }
    ) {
        launchBeamDocsAndWaitForHome()
        SystemClock.sleep(SETTLE_MS)
    }
}

/**
 * The probe's sections, in milliseconds: from `onCreate` to the first content and to the first
 * settled screen, the time the empty welcome stood, and the settled screen measured from the
 * system's `launching:` slice - the same origin as startup timing.
 */
@OptIn(ExperimentalMetricApi::class, ExperimentalPerfettoTraceProcessorApi::class)
private class StartupProbeMetric : TraceMetric() {
    override fun getMeasurements(
        captureInfo: Metric.CaptureInfo,
        traceSession: PerfettoTraceProcessor.Session
    ): List<Metric.Measurement> {
        val sections = traceSession.query(
            """
            SELECT s.name AS name, s.ts AS ts, s.dur AS dur
            FROM slice s
            JOIN process_track pt ON s.track_id = pt.id
            JOIN process p USING (upid)
            WHERE p.name LIKE '${captureInfo.targetPackageName}%'
              AND s.name LIKE 'StartupProbe.%'
              AND s.dur > 0
            """.trimIndent()
        ).toList()
        val launchStart = traceSession.query(
            "SELECT ts FROM slice WHERE name = 'launching: ${captureInfo.targetPackageName}' ORDER BY ts LIMIT 1"
        ).firstOrNull()?.long("ts")
        val toContent = sections.firstOrNull { it.string("name") == "StartupProbe.ToContent" }
        val toSettled = sections.firstOrNull { it.string("name") == "StartupProbe.ToSettled" }
        val emptyWelcomeNs = sections
            .filter { it.string("name") == "StartupProbe.EmptyWelcome" }
            .sumOf { it.long("dur") }
        return buildList {
            toContent?.let { add(Metric.Measurement("probeToContentMs", it.long("dur").nsToMs())) }
            toSettled?.let { settled ->
                add(Metric.Measurement("probeToSettledMs", settled.long("dur").nsToMs()))
                if (launchStart != null) {
                    val settledEnd = settled.long("ts") + settled.long("dur")
                    add(Metric.Measurement("launchToSettledMs", (settledEnd - launchStart).nsToMs()))
                }
            }
            add(Metric.Measurement("probeEmptyWelcomeMs", emptyWelcomeNs.nsToMs()))
        }
    }

    private fun Long.nsToMs(): Double = this / 1_000_000.0
}
