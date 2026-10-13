package com.rafaelpaula.beamdocs.core.ui.debug

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Trace
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.rafaelpaula.beamdocs.core.ui.BuildConfig

/**
 * Record of what a start shows on its way to Start: the shell, the documents surface, the
 * first-screen thumbnails and the entrance animations. It opens a window only in a debug build or
 * while a system trace is recording (a benchmark), so a user's release start never runs it.
 *
 * Changes go to memory. A debug build writes the whole sequence as one log line [DUMP_DELAY_MS]
 * after [begin], so the start it observes carries no per-frame logging; under a trace the time to
 * the first content and to the first settled screen become async trace sections (see
 * [StartupProbeTrace]). Main thread only. See [StartupStateRecorder] for what each entry means.
 */
object StartupStateProbe {
    private const val TAG = "BeamDocsStartupProbe"
    private const val DUMP_DELAY_MS = 3_000L
    private var recorder: StartupStateRecorder? = null
    private var trace: StartupProbeTrace? = null

    /** Whether a window is open. A plain field: an idle probe costs the composables one branch. */
    internal var active: Boolean = false
        private set

    /** The first statement of `Activity.onCreate`. A window already open keeps running. */
    fun begin(savedState: Boolean) {
        if (recorder != null) return
        val tracing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Trace.isEnabled()
        if (!BuildConfig.DEBUG && !tracing) return
        val opened = StartupStateRecorder(startedAtMillis = SystemClock.uptimeMillis())
        recorder = opened
        trace = if (tracing) StartupProbeTrace() else null
        active = true
        Handler(Looper.getMainLooper()).postDelayed({
            recorder = null
            trace = null
            active = false
            if (BuildConfig.DEBUG) Log.d(TAG, "startup.probe savedState=$savedState ${opened.summary()}")
        }, DUMP_DELAY_MS)
    }

    internal fun enter(surface: StartupSurface) = record { it.enter(surface, now()) }

    internal fun leave(surface: StartupSurface) = record { it.leave(surface, now()) }

    internal fun card(key: Any, hasThumbnail: Boolean, thumbnailUri: String?) =
        record { it.card(key, hasThumbnail, thumbnailUri, now()) }

    internal fun cardGone(key: Any) = record { it.cardGone(key, now()) }

    /** The image for [thumbnailUri] loaded or failed; either way its card shows its final state. */
    fun imageSettled(thumbnailUri: String?) {
        if (thumbnailUri == null) return
        record { it.imageSettled(thumbnailUri, now()) }
    }

    internal fun animation(token: Any, animation: StartupAnimation, running: Boolean) =
        record { it.animation(token, animation, running, now()) }

    /** The start-up splash lifted, for [reason]. Everything recorded before it was behind the splash. */
    fun reveal(reason: String) = record { it.reveal(reason, now()) }

    /** The open window's entries so far; null outside one. */
    internal fun currentSummary(): String? = recorder?.summary()

    private inline fun record(block: (StartupStateRecorder) -> Unit) {
        val open = recorder ?: return
        block(open)
        trace?.onScreen(open.screenLabel)
    }

    private fun now(): Long = SystemClock.uptimeMillis()
}

/**
 * Async trace sections from [StartupStateProbe.begin]: to the first content, to the first settled
 * screen, and each stretch of the empty welcome. A section the start never reaches stays open, so
 * a reader can tell it apart from a measured one. `ColdStartBenchmark` reads these names.
 */
@RequiresApi(Build.VERSION_CODES.Q)
private class StartupProbeTrace {
    private var contentOpen = true
    private var settledOpen = true
    private var emptyWelcomeOpen = false

    init {
        Trace.beginAsyncSection(TO_CONTENT, COOKIE)
        Trace.beginAsyncSection(TO_SETTLED, COOKIE)
    }

    fun onScreen(label: String) {
        val emptyWelcome = label == StartupSurface.HOME_EMPTY_WELCOME.label
        if (emptyWelcome != emptyWelcomeOpen) {
            if (emptyWelcome) {
                Trace.beginAsyncSection(EMPTY_WELCOME, COOKIE)
            } else {
                Trace.endAsyncSection(EMPTY_WELCOME, COOKIE)
            }
            emptyWelcomeOpen = emptyWelcome
        }
        if (contentOpen && label.startsWith(StartupStateRecorder.CONTENT_PLACEHOLDERS)) {
            Trace.endAsyncSection(TO_CONTENT, COOKIE)
            contentOpen = false
        }
        if (label.startsWith(StartupStateRecorder.CONTENT_SETTLED)) {
            if (contentOpen) Trace.endAsyncSection(TO_CONTENT, COOKIE)
            if (settledOpen) Trace.endAsyncSection(TO_SETTLED, COOKIE)
            contentOpen = false
            settledOpen = false
        }
    }

    private companion object {
        const val TO_CONTENT = "StartupProbe.ToContent"
        const val TO_SETTLED = "StartupProbe.ToSettled"
        const val EMPTY_WELCOME = "StartupProbe.EmptyWelcome"
        const val COOKIE = 0
    }
}

/** Marks [surface] as composed for as long as this call stays in composition. */
@Composable
fun StartupProbeSurface(surface: StartupSurface) {
    if (!StartupStateProbe.active) return
    DisposableEffect(surface) {
        StartupStateProbe.enter(surface)
        onDispose { StartupStateProbe.leave(surface) }
    }
}

/** One document card and the thumbnail it is waiting for, while it stays composed. */
@Composable
fun StartupProbeCard(key: Any, hasThumbnail: Boolean, thumbnailUri: String?) {
    if (!StartupStateProbe.active) return
    SideEffect { StartupStateProbe.card(key, hasThumbnail, thumbnailUri) }
    DisposableEffect(key) {
        onDispose { StartupStateProbe.cardGone(key) }
    }
}

/** Records [animation] while [running] reads true. Read from a snapshot flow, not recomposition. */
@Composable
fun StartupProbeAnimation(animation: StartupAnimation, running: () -> Boolean) {
    if (!StartupStateProbe.active) return
    val token = remember { Any() }
    val currentRunning by rememberUpdatedState(running)
    LaunchedEffect(token, animation) {
        try {
            snapshotFlow { currentRunning() }.collect { StartupStateProbe.animation(token, animation, it) }
        } finally {
            StartupStateProbe.animation(token, animation, false)
        }
    }
}
