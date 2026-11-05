package com.rafaelpaula.beamdocs.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test

/**
 * For a module whose unit tests read other modules' production sources from disk (static guards
 * that walk the repository at run time).
 *
 * Gradle only sees a test task's classpath as its input, so an edit to a scanned file in another
 * module leaves the task UP-TO-DATE and the guard never looks at it. This declares the shipped
 * source sets (`main`, `debug`, `release`) of every included project as inputs, so such an edit
 * reruns the task. Test sources are left out: no guard scans them, and a test-only edit elsewhere
 * should not rerun these tests.
 */
class RepositoryScanningTestsConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val scannedSourceDirs = rootProject.allprojects.flatMap { project ->
                SCANNED_SOURCE_SETS.map { sourceSet -> project.layout.projectDirectory.dir("src/$sourceSet") }
            }
            tasks.withType(Test::class.java).configureEach {
                inputs.files(scannedSourceDirs)
                    .withPropertyName("repositoryProductionSources")
                    .withPathSensitivity(PathSensitivity.RELATIVE)
                    .ignoreEmptyDirectories()
            }
        }
    }

    private companion object {
        val SCANNED_SOURCE_SETS = listOf("main", "debug", "release")
    }
}
