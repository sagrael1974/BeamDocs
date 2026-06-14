package com.rafaelpaula.beamdocs.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidComposeLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("beamdocs.android.library")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

            extensions.configure<LibraryExtension> {
                buildFeatures {
                    compose = true
                }
            }

            dependencies.add(
                "implementation",
                dependencies.platform(libs.findLibrary("androidx-compose-bom").get()),
            )
            dependencies.add("implementation", libs.findLibrary("androidx-ui").get())
            dependencies.add("implementation", libs.findLibrary("androidx-ui-graphics").get())
            dependencies.add("implementation", libs.findLibrary("androidx-ui-tooling-preview").get())
            dependencies.add("implementation", libs.findLibrary("androidx-material3").get())
        }
    }
}
