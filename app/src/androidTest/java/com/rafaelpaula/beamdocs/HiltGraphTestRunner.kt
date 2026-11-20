package com.rafaelpaula.beamdocs

import android.app.Application
import android.content.Context
import android.os.Bundle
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
    private var hiltGraph = false

    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application {
        hiltGraph = hiltGraphRequested()
        return super.newApplication(cl, if (hiltGraph) HiltTestApplication::class.java.name else className, context)
    }

    override fun onCreate(arguments: Bundle?) {
        // A property left at 1 by an interrupted graph run would put every later run on the wrong
        // application; fail it here with the fix instead of with unrelated Hilt errors.
        check(!hiltGraph || arguments?.getString("annotation") == HiltGraphTest::class.java.name) {
            "$HILT_GRAPH_PROPERTY is 1 outside a HiltGraphTest run; reset it: " +
                "adb shell setprop $HILT_GRAPH_PROPERTY 0"
        }
        super.onCreate(arguments)
    }

    private fun hiltGraphRequested(): Boolean {
        val process = Runtime.getRuntime().exec(arrayOf("getprop", HILT_GRAPH_PROPERTY))
        try {
            return process.inputStream.bufferedReader().use { it.readText().trim() == "1" }
        } finally {
            process.waitFor()
            process.destroy()
        }
    }

    private companion object {
        const val HILT_GRAPH_PROPERTY = "debug.beamdocs.hiltgraph"
    }
}

/** A `@HiltAndroidTest` that needs [HiltTestApplication]; see [HiltGraphTestRunner]. */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.CLASS)
annotation class HiltGraphTest
