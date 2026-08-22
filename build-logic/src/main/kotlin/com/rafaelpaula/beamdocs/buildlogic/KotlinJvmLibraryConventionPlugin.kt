package com.rafaelpaula.beamdocs.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

class KotlinJvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            configureKotlinJvm()

            dependencies.add("testImplementation", libs.findLibrary("junit").get())
        }
    }
}
