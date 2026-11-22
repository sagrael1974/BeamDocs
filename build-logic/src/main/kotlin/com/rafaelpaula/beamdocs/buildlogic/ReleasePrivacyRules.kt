package com.rafaelpaula.beamdocs.buildlogic

import java.io.File
import java.io.Serializable
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** One resolved external module of the release runtime classpath, without its version. */
data class ReleaseModule(val group: String, val name: String) : Serializable {
    override fun toString(): String = "$group:$name"
}

/**
 * A node of the release runtime graph: an external module, or a project of this build (the
 * `:app` root included), which is never an allowed entry point into Firebase or DataTransport.
 */
data class ReleaseGraphNode(val module: ReleaseModule?, val projectPath: String?) : Serializable {
    override fun toString(): String = module?.toString() ?: "project $projectPath"
}

/** One dependency edge (constraints excluded: a constraint alone never adds a module). */
data class ReleaseGraphEdge(val from: ReleaseGraphNode, val to: ReleaseModule) : Serializable

/** The resolved release runtime graph, reduced to what the privacy rules read. */
data class ReleaseDependencyGraph(
    val modules: Set<ReleaseModule>,
    val edges: Set<ReleaseGraphEdge>,
    val unresolved: Set<String>,
) : Serializable

/**
 * The single implementation site of the release privacy rules: what the shipped release may
 * ask for (merged manifest permissions) and which code it may carry (release runtime classpath).
 *
 * Every rule is an exact allow-list and fails closed: an extra entry is red, and so is a missing
 * one, so an empty or wrong input never passes. Changing a list is a reviewed product decision
 * (`BeamDocs_Security_Privacy_Architecture.md`), never a routine dependency bump.
 */
object ReleasePrivacyRules {

    /** The merged release manifest's permission set must equal this. */
    val ALLOWED_PERMISSIONS: Set<String> = setOf(
        // Due-date reminders post a local notification (app manifest).
        "android.permission.POST_NOTIFICATIONS",
        // Reminder work must survive a reboot (app manifest).
        "android.permission.RECEIVE_BOOT_COMPLETED",
        // Contributed by androidx.work:work-runtime (local background work only).
        "android.permission.WAKE_LOCK",
        // Contributed by androidx.work:work-runtime (its SystemForegroundService).
        "android.permission.FOREGROUND_SERVICE",
        // Contributed by androidx.core:core: signature-level guard for non-exported dynamic
        // receivers; release has no applicationIdSuffix, so the id is fixed.
        "com.rafaelpaula.beamdocs.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
    )

    /** Manifest elements that request a permission. */
    private val PERMISSION_ELEMENTS = setOf("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m")

    private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

    /** Every `androidx` group is allowed by prefix: Jetpack libraries, local by design. */
    private const val ANDROIDX_GROUP = "androidx"

    /** Exact non-androidx groups allowed on the release runtime classpath. */
    val ALLOWED_GROUPS: Set<String> = setOf(
        "com.google.accompanist", // Compose drawable painter (via Coil).
        "com.google.android.datatransport", // ML Kit transitive only; restricted below.
        "com.google.android.gms", // Play services for ML Kit only; restricted below.
        "com.google.android.odml", // On-device ML runtime used by ML Kit.
        "com.google.code.findbugs", // Annotations only (jsr305).
        "com.google.dagger", // Hilt dependency injection.
        "com.google.firebase", // ML Kit transitive only; restricted below.
        "com.google.guava", // ListenableFuture and Guava (Jetpack and ML Kit).
        "com.google.mlkit", // On-device document scanner, OCR and language id.
        "com.jakewharton.timber", // Local logging facade.
        "com.squareup.okio", // I/O primitives used by Coil (no network module).
        "com.tom-roush", // PdfBox-Android: local PDF processing.
        "io.coil-kt.coil3", // Image loading from local files (no network module).
        "jakarta.inject", // Injection annotations.
        "javax.inject", // Injection annotations.
        "org.bouncycastle", // Cryptography pulled in by PdfBox-Android.
        "org.jetbrains", // Annotations.
        "org.jetbrains.androidx.lifecycle", // Multiplatform lifecycle (Compose).
        "org.jetbrains.androidx.savedstate", // Multiplatform savedstate (Compose).
        "org.jetbrains.compose.animation", // Compose Multiplatform runtime pieces.
        "org.jetbrains.compose.foundation", // Compose Multiplatform runtime pieces.
        "org.jetbrains.compose.runtime", // Compose Multiplatform runtime pieces.
        "org.jetbrains.compose.ui", // Compose Multiplatform runtime pieces.
        "org.jetbrains.kotlin", // Kotlin standard library.
        "org.jetbrains.kotlinx", // Coroutines and atomicfu.
        "org.jspecify", // Nullness annotations.
    )

    /** Groups whose artifact set is pinned exactly: telemetry-capable Google stacks. */
    private const val FIREBASE_GROUP = "com.google.firebase"
    private const val DATATRANSPORT_GROUP = "com.google.android.datatransport"
    private const val PLAY_SERVICES_GROUP = "com.google.android.gms"
    private val RESTRICTED_GROUPS = setOf(FIREBASE_GROUP, DATATRANSPORT_GROUP, PLAY_SERVICES_GROUP)

    /** The artifacts allowed in [RESTRICTED_GROUPS]; the shipped set must equal this. */
    val ALLOWED_RESTRICTED_MODULES: Set<ReleaseModule> = setOf(
        // Firebase and DataTransport: transitive dependencies of ML Kit, not used by BeamDocs.
        ReleaseModule(FIREBASE_GROUP, "firebase-annotations"),
        ReleaseModule(FIREBASE_GROUP, "firebase-components"),
        ReleaseModule(FIREBASE_GROUP, "firebase-encoders"),
        ReleaseModule(FIREBASE_GROUP, "firebase-encoders-json"),
        ReleaseModule(DATATRANSPORT_GROUP, "transport-api"),
        ReleaseModule(DATATRANSPORT_GROUP, "transport-backend-cct"),
        ReleaseModule(DATATRANSPORT_GROUP, "transport-runtime"),
        // Play services: the ML Kit document scanner and text recognition, plus their base.
        ReleaseModule(PLAY_SERVICES_GROUP, "play-services-base"),
        ReleaseModule(PLAY_SERVICES_GROUP, "play-services-basement"),
        ReleaseModule(PLAY_SERVICES_GROUP, "play-services-tasks"),
        ReleaseModule(PLAY_SERVICES_GROUP, "play-services-mlkit-document-scanner"),
        ReleaseModule(PLAY_SERVICES_GROUP, "play-services-mlkit-text-recognition"),
        ReleaseModule(PLAY_SERVICES_GROUP, "play-services-mlkit-text-recognition-common"),
    )

    /** Firebase and DataTransport may only be pulled in by ML Kit, never by BeamDocs code. */
    private val ML_KIT_ONLY_GROUPS = setOf(FIREBASE_GROUP, DATATRANSPORT_GROUP)

    fun readManifestPermissions(manifest: File): Result<Set<String>> = runCatching {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        }
        val root = factory.newDocumentBuilder().parse(manifest).documentElement
        require(root.tagName == "manifest") { "merged release manifest has no <manifest> root" }
        PERMISSION_ELEMENTS.flatMap { tag ->
            val nodes = root.getElementsByTagName(tag)
            (0 until nodes.length).map { index ->
                val name = (nodes.item(index) as Element).getAttributeNS(ANDROID_NAMESPACE, "name")
                require(name.isNotEmpty()) { "<$tag> without android:name in the merged release manifest" }
                name
            }
        }.toSet()
    }

    fun permissionViolations(permissions: Set<String>): List<String> {
        val rule = "rule: merged release manifest permissions must equal the allow-list"
        return (permissions - ALLOWED_PERMISSIONS).sorted().map { "permission $it is not allowed ($rule)" } +
            (ALLOWED_PERMISSIONS - permissions).sorted().map { "permission $it is missing ($rule)" }
    }

    fun dependencyViolations(graph: ReleaseDependencyGraph): List<String> {
        val violations = mutableListOf<String>()
        graph.unresolved.sorted().forEach {
            violations += "dependency $it is unresolved (rule: the release graph must resolve completely)"
        }
        graph.modules.filterNot { isAllowedGroup(it.group) }.sortedBy(ReleaseModule::toString).forEach {
            violations += "module $it is in a group outside the allow-list (rule: release dependency groups)"
        }
        val restricted = graph.modules.filterTo(mutableSetOf()) { it.group in RESTRICTED_GROUPS }
        val restrictedRule = "rule: Firebase, DataTransport and Play services artifacts must equal the allow-list"
        (restricted - ALLOWED_RESTRICTED_MODULES).sortedBy(ReleaseModule::toString).forEach {
            violations += "module $it is not allowed ($restrictedRule)"
        }
        (ALLOWED_RESTRICTED_MODULES - restricted).sortedBy(ReleaseModule::toString).forEach {
            violations += "module $it is missing ($restrictedRule)"
        }
        graph.edges
            .filter { it.to.group in ML_KIT_ONLY_GROUPS && it.from.module?.group !in ML_KIT_ONLY_GROUPS }
            .filterNot { isMlKitEntryPoint(it.from) }
            .map { "${it.from} -> ${it.to}" }
            .sorted()
            .forEach {
                violations += "edge $it enters Firebase/DataTransport outside ML Kit " +
                    "(rule: only com.google.mlkit:* or play-services-mlkit-* may depend on them)"
            }
        return violations
    }

    private fun isAllowedGroup(group: String): Boolean =
        group == ANDROIDX_GROUP || group.startsWith("$ANDROIDX_GROUP.") || group in ALLOWED_GROUPS

    private fun isMlKitEntryPoint(node: ReleaseGraphNode): Boolean {
        val module = node.module ?: return false
        return module.group == "com.google.mlkit" ||
            (module.group == PLAY_SERVICES_GROUP && module.name.startsWith("play-services-mlkit-"))
    }
}
