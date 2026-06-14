package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModuleDependencyDirectionTest {
    @Test
    fun productionModuleDependenciesFollowBeamDocsDirection() {
        val violations = projectDependencies()
            .filterNot { it in knownTransitionDependencies }
            .flatMap { dependency ->
                forbiddenDependencyReasons(dependency).map { reason ->
                    "${dependency.source} -> ${dependency.target} ($reason)"
                }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Production module dependencies must follow BeamDocs direction:")
                appendLine("feature -> domain/core/contracts, data -> domain/core/data, domain -> domain/core, app -> composition root.")
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    private fun forbiddenDependencyReasons(dependency: ModuleDependency): List<String> {
        val source = dependency.source
        val target = dependency.target
        val reasons = mutableListOf<String>()

        when {
            source.startsWith(":domain:") && target.startsWith(":app") ->
                reasons += "domain-must-not-depend-on-app"
            source.startsWith(":domain:") && target.startsWith(":data:") ->
                reasons += "domain-must-not-depend-on-data"
            source.startsWith(":domain:") && target.startsWith(":feature:") ->
                reasons += "domain-must-not-depend-on-feature"
            source.startsWith(":domain:") && target.startsWith(":ui:") ->
                reasons += "domain-must-not-depend-on-ui-contracts"

            source.startsWith(":data:") && target.startsWith(":app") ->
                reasons += "data-must-not-depend-on-app"
            source.startsWith(":data:") && target.startsWith(":feature:") ->
                reasons += "data-must-not-depend-on-feature"

            source.startsWith(":feature:") && target.startsWith(":app") ->
                reasons += "feature-must-not-depend-on-app"
            source.startsWith(":feature:") && target.startsWith(":data:") ->
                reasons += "feature-must-not-depend-on-data"
            source.startsWith(":feature:") && target.startsWith(":feature:") ->
                reasons += "feature-must-not-depend-on-feature"

            source.startsWith(":core:") && target.startsWith(":app") ->
                reasons += "core-must-not-depend-on-app"
            source.startsWith(":core:") && target.startsWith(":data:") ->
                reasons += "core-must-not-depend-on-data"
            source.startsWith(":core:") && target.startsWith(":feature:") ->
                reasons += "core-must-not-depend-on-feature"
            source.startsWith(":core:") && target.startsWith(":ui:") ->
                reasons += "core-must-not-depend-on-ui-contracts"

            source == ":ui:document-contract" && target.startsWith(":app") ->
                reasons += "document-contract-must-not-depend-on-app"
            source == ":ui:document-contract" && target.startsWith(":data:") ->
                reasons += "document-contract-must-not-depend-on-data"
            source == ":ui:document-contract" && target.startsWith(":feature:") ->
                reasons += "document-contract-must-not-depend-on-feature"
        }

        return reasons
    }

    private fun projectDependencies(): List<ModuleDependency> {
        val modules = includedModules()
        return modules.flatMap { module ->
            val buildFile = rootDir.resolve(module.removePrefix(":").replace(":", File.separator))
                .resolve("build.gradle.kts")
            if (!buildFile.exists()) return@flatMap emptyList()

            dependencyPattern.findAll(buildFile.readText())
                .mapNotNull { match ->
                    val configuration = match.groupValues[1]
                    val target = match.groupValues[2]
                    if (!configuration.isProductionConfiguration()) return@mapNotNull null
                    ModuleDependency(source = module, target = target)
                }
                .toList()
        }
    }

    private fun includedModules(): List<String> =
        includePattern.findAll(rootDir.resolve("settings.gradle.kts").readText())
            .map { it.groupValues[1] }
            .filterNot { it.startsWith(":test-utils:") }
            .toList()

    private fun String.isProductionConfiguration(): Boolean {
        val lower = lowercase()
        return "test" !in lower && !lower.startsWith("debug")
    }

    private data class ModuleDependency(
        val source: String,
        val target: String,
    )

    private companion object {
        val rootDir: File = File("..").canonicalFile
        val includePattern = Regex("""include\("(:[^"]+)"\)""")
        val dependencyPattern = Regex("""(\w+)\(project\("(:[^"]+)"\)\)""")
        val knownTransitionDependencies = setOf(
            ModuleDependency(":feature:settings", ":data:backup"),
            ModuleDependency(":feature:settings", ":data:settings"),
            ModuleDependency(":feature:settings", ":data:signatures"),
            ModuleDependency(":feature:signatures", ":data:signatures"),
        )
    }
}
