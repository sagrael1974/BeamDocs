package com.rafaelpaula.beamdocs.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.artifacts.result.UnresolvedDependencyResult
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

/**
 * Checks what the release build actually ships against [ReleasePrivacyRules]: the `release`
 * variant's merged manifest (AGP artifacts API, no R8 needed) and its resolved runtime classpath.
 *
 * Only the `release` variant is checked; `debug`, `benchmarkRelease` and `nonMinifiedRelease`
 * are not shipped. The task is registered eagerly and only wired in `onVariants`, so if the
 * `release` variant ever disappears the task fails on its missing inputs instead of passing.
 */
class ReleasePrivacyConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.withPlugin("com.android.application") {
                val verify = tasks.register<VerifyReleasePrivacyTask>(TASK_NAME) {
                    group = "verification"
                    description = "Checks the release manifest permissions and runtime dependencies against the privacy allow-lists."
                    report.set(layout.buildDirectory.file("reports/release-privacy/$TASK_NAME.txt"))
                }
                val components = extensions.getByType<ApplicationAndroidComponentsExtension>()
                components.onVariants(components.selector().withName(RELEASE_VARIANT)) { variant ->
                    val graph = variant.runtimeConfiguration.incoming.resolutionResult.rootComponent
                        .map(::toReleaseGraph)
                    verify.configure {
                        mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                        dependencyGraph.set(graph)
                    }
                }
            }
        }
    }

    private companion object {
        const val TASK_NAME = "verifyReleasePrivacy"
        const val RELEASE_VARIANT = "release"
    }
}

/** Walks the resolved graph once and keeps only modules, real edges and unresolved requests. */
private fun toReleaseGraph(root: ResolvedComponentResult): ReleaseDependencyGraph {
    val modules = mutableSetOf<ReleaseModule>()
    val edges = mutableSetOf<ReleaseGraphEdge>()
    val unresolved = mutableSetOf<String>()
    val visited = mutableSetOf<ResolvedComponentResult>()
    val queue = ArrayDeque(listOf(root))
    while (queue.isNotEmpty()) {
        val component = queue.removeFirst()
        if (!visited.add(component)) continue
        val from = component.toNode()
        component.module()?.let(modules::add)
        component.dependencies.forEach { dependency ->
            when (dependency) {
                is ResolvedDependencyResult -> if (!dependency.isConstraint) {
                    val selected = dependency.selected
                    selected.module()?.let { edges += ReleaseGraphEdge(from, it) }
                    queue.addLast(selected)
                }
                is UnresolvedDependencyResult -> unresolved += dependency.requested.displayName
            }
        }
    }
    return ReleaseDependencyGraph(modules, edges, unresolved)
}

private fun ResolvedComponentResult.module(): ReleaseModule? =
    (id as? ModuleComponentIdentifier)?.let { ReleaseModule(it.group, it.module) }

/** A project of this build, or any other non-module component, is never an ML Kit entry point. */
private fun ResolvedComponentResult.toNode(): ReleaseGraphNode {
    val module = module() ?: return ReleaseGraphNode(null, (id as? ProjectComponentIdentifier)?.projectPath ?: id.displayName)
    return ReleaseGraphNode(module, null)
}

abstract class VerifyReleasePrivacyTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val dependencyGraph: Property<ReleaseDependencyGraph>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val permissions = ReleasePrivacyRules.readManifestPermissions(mergedManifest.get().asFile)
        val graph = dependencyGraph.get()
        val violations = permissions.fold(
            onSuccess = ReleasePrivacyRules::permissionViolations,
            // Only our own messages are printed: parser and I/O messages can carry absolute paths.
            onFailure = { error ->
                val reason = (error as? IllegalArgumentException)?.message ?: error.javaClass.simpleName
                listOf("merged release manifest is unreadable: $reason (rule: fail closed)")
            },
        ) + ReleasePrivacyRules.dependencyViolations(graph)
        if (violations.isNotEmpty()) {
            throw GradleException(
                "Release privacy gate failed (plugin beamdocs.release.privacy, app/build.gradle.kts):\n" +
                    violations.joinToString("\n") { "  - $it" } +
                    "\nAllow-list changes are reviewed product decisions; see BeamDocs_Security_Privacy_Architecture.md.",
            )
        }
        report.get().asFile.writeText(
            "release privacy gate passed: ${permissions.getOrThrow().size} permissions, " +
                "${graph.modules.size} external modules\n",
        )
    }
}
