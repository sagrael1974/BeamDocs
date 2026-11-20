package com.rafaelpaula.beamdocs

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.runner.AndroidJUnitRunner
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assume.assumeTrue
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/**
 * Runs `@HiltAndroidTest` graph tests on [HiltTestApplication], which builds its component from the
 * production modules. It is a second instrumentation (see `src/androidTest/AndroidManifest.xml`)
 * because the default runner must keep [ScannerApp]: other instrumented tests rely on it.
 */
class HiltGraphTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, HiltTestApplication::class.java.name, context)
}

/**
 * Skips a Hilt graph test under the default runner, whose application is [ScannerApp]. Order it
 * before `HiltAndroidRule`, which fails on any other application.
 */
class RequiresHiltGraphRunner : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            assumeTrue(
                "runs only under HiltGraphTestRunner",
                ApplicationProvider.getApplicationContext<Context>() is HiltTestApplication
            )
            base.evaluate()
        }
    }
}
