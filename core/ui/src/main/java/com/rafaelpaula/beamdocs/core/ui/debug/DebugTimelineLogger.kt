package com.rafaelpaula.beamdocs.core.ui.debug

import android.os.SystemClock
import android.util.Log
import com.rafaelpaula.beamdocs.core.ui.BuildConfig
import java.util.concurrent.atomic.AtomicLong

object DebugTimelineLogger {
    private const val TAG = "BeamDocsTimeline"
    private val processStartedAt = SystemClock.uptimeMillis()
    private val sequence = AtomicLong(0L)

    fun mark(event: String, vararg fields: Pair<String, Any?>) {
        if (!BuildConfig.DEBUG) return

        val elapsed = SystemClock.uptimeMillis() - processStartedAt
        val id = sequence.incrementAndGet()
        val suffix = fields.joinToString(separator = " ") { (key, value) ->
            "$key=${value.toTimelineValue()}"
        }
        Log.d(TAG, "#$id +${elapsed}ms $event $suffix".trimEnd())
    }

    private fun Any?.toTimelineValue(): String = when (this) {
        null -> "null"
        is Boolean -> if (this) "true" else "false"
        is Number -> toString()
        is Enum<*> -> name
        else -> toString()
            .replace('\n', ' ')
            .replace('\r', ' ')
            .take(80)
    }
}
