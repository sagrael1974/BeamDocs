package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MonolithPackageBoundaryTest {
    @Test
    fun currentMonolithDoesNotAddNewForbiddenPackageDependencies() {
        val sources = includedModules()
            .flatMap { module ->
                KotlinSourceScanner.scan(
                    root = moduleDir(module).resolve("src/main"),
                    relativePathPrefix = "${module.removePrefix(":")}/src/main",
                )
            }
        assertTrue(
            "Monolith package-boundary gate must scan at least one production Kotlin file.",
            sources.isNotEmpty(),
        )

        val actualViolations = sources
            .flatMap(::findForbiddenDependencies)
            .map { it.toBaselineLine() }
            .sorted()

        val expectedViolations = knownMonolithBoundaryDebt
            .map(KnownMonolithBoundaryDebt::baselineLine)
            .toSet()
        val actualViolationSet = actualViolations.toSet()
        val addedViolations = actualViolationSet - expectedViolations
        val removedViolations = expectedViolations - actualViolationSet

        assertTrue(
            buildString {
                appendLine("Monolith package-boundary baseline changed.")
                appendLine("Scanned ${sources.size} production Kotlin files across ${includedModules().size} modules.")
                appendLine("Known baseline debt:")
                knownMonolithBoundaryDebt.forEach { appendLine(it.describe()) }
                if (addedViolations.isNotEmpty()) {
                    appendLine("New forbidden dependencies:")
                    addedViolations.forEach { appendLine(it) }
                }
                if (removedViolations.isNotEmpty()) {
                    appendLine("Resolved baseline entries to remove:")
                    removedViolations.forEach { appendLine(it) }
                }
            },
            addedViolations.isEmpty() && removedViolations.isEmpty(),
        )
    }

    private fun findForbiddenDependencies(source: KotlinSource): List<BoundaryViolation> {
        val layer = source.packageName.toBeamLayer() ?: return emptyList()

        return source.imports.mapNotNull { importName ->
            val reason = when {
                layer == BeamLayer.Domain && importName.startsWith("android.") ->
                    "domain-imports-android"
                layer == BeamLayer.Domain && importName.startsWith("androidx.compose.") ->
                    "domain-imports-compose"
                layer == BeamLayer.Domain && importName.startsWith("androidx.room.") ->
                    "domain-imports-room"
                layer == BeamLayer.Domain && importName.startsWith("dagger.") ->
                    "domain-imports-dagger"
                layer == BeamLayer.Domain && importName.startsWith("com.rafaelpaula.beamdocs.") &&
                    importName.toBeamLayer() == BeamLayer.Data ->
                    "domain-imports-data"
                layer == BeamLayer.Data && importName.startsWith("com.rafaelpaula.beamdocs.") &&
                    importName.toBeamLayer() == BeamLayer.Ui ->
                    "data-imports-ui"
                layer == BeamLayer.Core && importName.startsWith("com.rafaelpaula.beamdocs.") &&
                    importName.toBeamLayer() == BeamLayer.Ui ->
                    "core-imports-feature-ui"
                else -> null
            }

            reason?.let {
                BoundaryViolation(
                    relativePath = source.relativePath,
                    packageName = source.packageName,
                    importName = importName,
                    reason = it,
                )
            }
        }
    }

    private data class SourceLine(
        val packageName: String?,
        val imports: List<String>,
    )

    private data class KotlinSource(
        val relativePath: String,
        val packageName: String,
        val imports: List<String>,
    )

    private data class BoundaryViolation(
        val relativePath: String,
        val packageName: String,
        val importName: String,
        val reason: String,
    ) {
        fun toBaselineLine(): String = "$reason|$relativePath|$packageName|$importName"
    }

    private data class KnownMonolithBoundaryDebt(
        val baselineLine: String,
        val owner: String,
        val reason: String,
        val removalPlan: String,
    ) {
        fun describe(): String =
            "- $baselineLine, owner=$owner, reason=$reason, removalPlan=$removalPlan"
    }

    private object KotlinSourceScanner {
        fun scan(root: File, relativePathPrefix: String): List<KotlinSource> =
            if (!root.isDirectory) {
                emptyList()
            } else {
                root.walkTopDown()
                    .filter { it.isFile && it.extension == "kt" }
                    .mapNotNull { file ->
                        val sourceLine = parse(file.readLines())
                        val packageName = sourceLine.packageName ?: return@mapNotNull null
                        KotlinSource(
                            relativePath = "$relativePathPrefix/${file.relativeTo(root).invariantSeparatorsPath}",
                            packageName = packageName,
                            imports = sourceLine.imports,
                        )
                    }
                    .toList()
            }

        private fun parse(lines: List<String>): SourceLine {
            var packageName: String? = null
            val imports = mutableListOf<String>()

            lines.forEach { line ->
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("package ") -> {
                        packageName = trimmed.removePrefix("package ").trim()
                    }
                    trimmed.startsWith("import ") -> {
                        imports += trimmed
                            .removePrefix("import ")
                            .substringBefore(" as ")
                            .trim()
                    }
                }
            }

            return SourceLine(packageName = packageName, imports = imports)
        }
    }

    private companion object {
        val rootDir: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { directory -> directory.parentFile }
            .filterNotNull()
            .first { directory -> directory.resolve("settings.gradle.kts").isFile }
        val includePattern = Regex("""include\("(:[^"]+)"\)""")

        val knownMonolithBoundaryDebt = listOf(
            KnownMonolithBoundaryDebt(
                baselineLine = "core-imports-feature-ui|app/src/main/java/com/rafaelpaula/beamdocs/core/security/AppLockGate.kt|com.rafaelpaula.beamdocs.core.security|com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons",
                owner = "App Lock platform boundary",
                reason = "The app-owned AppLockGate remains in a legacy core.security package while it renders the lock screen with shared core UI tokens.",
                removalPlan = "Move the App Lock Compose gate to an app UI package when the legacy app-owned core package is split.",
            ),
            KnownMonolithBoundaryDebt(
                baselineLine = "core-imports-feature-ui|app/src/main/java/com/rafaelpaula/beamdocs/core/security/AppLockGate.kt|com.rafaelpaula.beamdocs.core.security|com.rafaelpaula.beamdocs.core.ui.theme.BeamUi",
                owner = "App Lock platform boundary",
                reason = "The app-owned AppLockGate remains in a legacy core.security package while it renders the lock screen with shared core UI tokens.",
                removalPlan = "Move the App Lock Compose gate to an app UI package when the legacy app-owned core package is split.",
            ),
            KnownMonolithBoundaryDebt(
                baselineLine = "core-imports-feature-ui|app/src/main/java/com/rafaelpaula/beamdocs/core/security/AppLockGate.kt|com.rafaelpaula.beamdocs.core.security|com.rafaelpaula.beamdocs.core.ui.R",
                owner = "App Lock platform boundary",
                reason = "The app_lock_* strings are canonical in :core:ui, so the same legacy core.security package now reads the shared R alongside the shared UI tokens above.",
                removalPlan = "Move the App Lock Compose gate to an app UI package when the legacy app-owned core package is split.",
            ),
        )

        fun includedModules(): List<String> =
            includePattern.findAll(rootDir.resolve("settings.gradle.kts").readText())
                .map { it.groupValues[1] }
                .toList()

        fun moduleDir(module: String): File =
            rootDir.resolve(module.removePrefix(":").replace(":", File.separator))
    }
}

private enum class BeamLayer {
    Core,
    Data,
    Domain,
    Ui,
}

private fun String.toBeamLayer(): BeamLayer? {
    val parts = removePrefix("com.rafaelpaula.beamdocs.").split(".")

    return when {
        "ui" in parts -> BeamLayer.Ui
        parts.firstOrNull() == "core" -> BeamLayer.Core
        "data" in parts -> BeamLayer.Data
        "domain" in parts -> BeamLayer.Domain
        else -> null
    }
}
