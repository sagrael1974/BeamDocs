package com.rafaelpaula.beamdocs.documents.ui.viewer

import android.os.Trace

internal inline fun <T> traceViewerSection(name: String, block: () -> T): T {
    val tracing = try {
        Trace.beginSection(name)
        true
    } catch (_: Throwable) {
        false
    }
    return try {
        block()
    } finally {
        if (tracing) {
            try {
                Trace.endSection()
            } catch (_: Throwable) {
                // Local JVM tests do not provide Android tracing.
            }
        }
    }
}
