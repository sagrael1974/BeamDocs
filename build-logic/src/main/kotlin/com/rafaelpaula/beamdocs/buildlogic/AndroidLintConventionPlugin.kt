package com.rafaelpaula.beamdocs.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

/**
 * Lint policy shared by every Android module. Exactly these rules are errors;
 * every other rule keeps its default severity (no checkOnly, no
 * warningsAsErrors, no disable, no checkDependencies).
 *
 * `LintBaselineFixed` makes a fixed issue that stays in a baseline fail the
 * build. A module has a baseline only if it ships `lint-baseline.xml`, which
 * holds only violations of these rules that predate the convention.
 */
class AndroidLintConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            val configureLint = {
                extensions.getByType<CommonExtension>().lint.apply {
                    error.addAll(ERROR_RULES)
                    val baselineFile = file("lint-baseline.xml")
                    if (baselineFile.exists()) {
                        baseline = baselineFile
                    }
                }
            }
            pluginManager.withPlugin("com.android.library") { configureLint() }
            pluginManager.withPlugin("com.android.application") { configureLint() }
        }
    }

    private companion object {
        val ERROR_RULES = listOf(
            "NewApi",
            "InlinedApi",
            "MissingTranslation",
            "MissingQuantity",
            "WrongThread",
            "LintBaselineFixed",
        )
    }
}
