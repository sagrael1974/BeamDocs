package com.rafaelpaula.beamdocs.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            pluginManager.apply("beamdocs.android.lint")

            extensions.configure<LibraryExtension> {
                compileSdk = 37

                defaultConfig {
                    minSdk = 29
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }

                // A library test APK otherwise targets minSdk (29). On a current device that
                // opens DeprecatedTargetSdkVersionDialog over every test activity, which keeps
                // window focus: the soft keyboard never shows and Espresso cannot inject Back.
                // Match the app's targetSdk so instrumentation runs the way the app does.
                testOptions {
                    targetSdk = 36
                }

                compileOptions {
                    sourceCompatibility = javaVersion
                    targetCompatibility = javaVersion
                }
            }

            configureKotlinAndroid()
        }
    }
}
