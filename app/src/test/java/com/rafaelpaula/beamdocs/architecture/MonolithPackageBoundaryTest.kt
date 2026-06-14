package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MonolithPackageBoundaryTest {
    @Test
    fun currentMonolithDoesNotAddNewForbiddenPackageDependencies() {
        val actualViolations = KotlinSourceScanner.scan(mainSourceRoot)
            .flatMap(::findForbiddenDependencies)
            .map { it.toBaselineLine() }
            .sorted()

        val expectedViolations = knownMonolithBoundaryDebt.toSet()
        val actualViolationSet = actualViolations.toSet()
        val addedViolations = actualViolationSet - expectedViolations
        val removedViolations = expectedViolations - actualViolationSet

        assertTrue(
            buildString {
                appendLine("Monolith package-boundary baseline changed.")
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

    private object KotlinSourceScanner {
        fun scan(root: File): List<KotlinSource> =
            root.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .mapNotNull { file ->
                    val sourceLine = parse(file.readLines())
                    val packageName = sourceLine.packageName ?: return@mapNotNull null
                    KotlinSource(
                        relativePath = file.relativeTo(root).invariantSeparatorsPath,
                        packageName = packageName,
                        imports = sourceLine.imports,
                    )
                }
                .toList()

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
        val mainSourceRoot = File("src/main/java")

        val knownMonolithBoundaryDebt = listOf(
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.documents.ui.list.DocumentsRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.documents.ui.list.DocumentsTopLevelMode",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.documents.ui.list.DocumentsViewModel",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentRemindersRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.paywall.ui.PaywallRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.scanner.ui.ScanUiState",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.scanner.ui.toActionRes",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.scanner.ui.toMessageRes",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.scanner.ui.toPaywallSource",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.settings.ui.BackupSettingsRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.settings.ui.SettingsPrivacyRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.settings.ui.SettingsRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.settings.ui.SignatureSettingsRoute",
            "core-imports-feature-ui|com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt|com.rafaelpaula.beamdocs.core.navigation|com.rafaelpaula.beamdocs.signatures.ui.SignDocumentRoute",
        ).sorted()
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
        parts.firstOrNull() == "core" -> BeamLayer.Core
        "data" in parts -> BeamLayer.Data
        "domain" in parts -> BeamLayer.Domain
        "ui" in parts -> BeamLayer.Ui
        else -> null
    }
}
