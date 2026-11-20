package com.rafaelpaula.beamdocs

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import dagger.hilt.android.testing.HiltTestApplication

/**
 * The `:app` instrumentation runner. By default it keeps [ScannerApp], which other instrumented
 * tests rely on. A [HiltGraphTest] run needs [HiltTestApplication], which builds its component from
 * the production modules. The application is created before the runner sees any `-e` argument, so
 * that run is requested by a debug property set around it:
 *
 * ```
 * adb shell setprop debug.beamdocs.hiltgraph 1
 * adb shell am instrument -w -e annotation com.rafaelpaula.beamdocs.HiltGraphTest \
 *     com.rafaelpaula.beamdocs.test/com.rafaelpaula.beamdocs.HiltGraphTestRunner
 * adb shell setprop debug.beamdocs.hiltgraph 0
 * ```
 *
 * Gradle runs pass `notAnnotation` for [HiltGraphTest], so those tests never meet [ScannerApp].
 */
class HiltGraphTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(
            cl,
            if (hiltGraphRequested()) HiltTestApplication::class.java.name else className,
            context
        )

    private fun hiltGraphRequested(): Boolean = runCatching {
        Runtime.getRuntime().exec(arrayOf("getprop", HILT_GRAPH_PROPERTY)).inputStream
            .bufferedReader().use { it.readText().trim() == "1" }
    }.getOrDefault(false)

    private companion object {
        const val HILT_GRAPH_PROPERTY = "debug.beamdocs.hiltgraph"
    }
}

/** A `@HiltAndroidTest` that needs [HiltTestApplication]; see [HiltGraphTestRunner]. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class HiltGraphTest
