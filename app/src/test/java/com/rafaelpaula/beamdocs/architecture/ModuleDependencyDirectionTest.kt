package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModuleDependencyDirectionTest {
    @Test
    fun productionModuleDependenciesFollowBeamDocsDirection() {
        val violations = projectDependencies()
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
                appendLine("No transitional production dependency exceptions are allowed.")
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    @Test
    fun featureProductionSourcesDoNotImportDataPackages() {
        val violations = includedModules()
            .filter { it.startsWith(":feature:") }
            .flatMap { module ->
                productionKotlinFiles(module).flatMap { file ->
                    importsIn(file)
                        .filter { importedPackage -> ".data." in importedPackage }
                        .map { importedPackage ->
                            "${module}:${file.relativeTo(moduleDir(module)).invariantSeparatorsPath} imports $importedPackage"
                        }
                }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Feature modules must not import data implementation packages.")
                appendLine("Use domain/core/platform contracts and keep data adapters behind data modules.")
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    @Test
    fun domainProductionSourcesStayJvmPure() {
        val violations = includedModules()
            .filter { it.startsWith(":domain:") }
            .flatMap { module ->
                productionKotlinFiles(module).flatMap { file ->
                    importsIn(file)
                        .mapNotNull { importedPackage ->
                            domainPurityViolation(importedPackage)?.let { reason ->
                                "${module}:${file.relativeTo(moduleDir(module)).invariantSeparatorsPath} imports $importedPackage ($reason)"
                            }
                        }
                }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Domain modules must remain JVM-only boundaries.")
                appendLine("Android framework, Room, Compose, Dagger and Hilt imports are forbidden; javax.inject.Inject is allowed.")
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    @Test
    fun productionSourcesDoNotContainReleaseEntitlementBypasses() {
        val violations = productionKotlinFiles()
            .flatMap { file ->
                val relativePath = file.relativeTo(rootDir).invariantSeparatorsPath
                releaseEntitlementBypassPatterns.mapNotNull { pattern ->
                    if (pattern.regex.containsMatchIn(file.readText())) {
                        "$relativePath: ${pattern.reason}"
                    } else {
                        null
                    }
                }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Production source sets must not contain fake Pro entitlement bypasses.")
                appendLine("Debug QA toggles belong in debug/test source sets only.")
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    @Test
    fun featureViewModelsDoNotOwnPlatformOrRawFileBoundaries() {
        val violations = includedModules()
            .filter { it.startsWith(":feature:") }
            .flatMap { module ->
                productionKotlinFiles(module)
                    .filter { file -> file.name.endsWith("ViewModel.kt") }
                    .flatMap { file ->
                        val sourceKey = file.sourceKey()
                        featureViewModelBoundaryPatterns
                            .filter { pattern -> pattern.regex.containsMatchIn(file.readText()) }
                            .filterNot { pattern ->
                                architectureExceptions.any { exception ->
                                    exception.matches(sourceKey, pattern.id)
                                }
                            }
                            .map { pattern ->
                                "$sourceKey: ${pattern.reason}"
                            }
                    }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Feature ViewModels must not own platform/storage workflow boundaries.")
                appendLine("Move Context, ContentResolver, BitmapFactory, direct File/raw path APIs and raw Uri handling behind use cases or platform contracts.")
                appendLine("Allowed legacy hotspots must be listed with owner, reason and removal plan:")
                architectureExceptions
                    .filter { it.gate == Gate.FeatureViewModelPlatformBoundary }
                    .forEach { appendLine(it.describe()) }
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    @Test
    fun productionDomainAndDataPackagesStayInOwningModulesOrAllowlist() {
        val violations = productionKotlinFiles()
            .mapNotNull { file ->
                val packageName = packageNameIn(file) ?: return@mapNotNull null
                val sourceKey = file.sourceKey()
                val module = moduleFor(file)
                val boundary = when {
                    ".domain." in packageName && !module.startsWith(":domain:") ->
                        "domain-package-outside-domain-module"
                    packageName.endsWith(".domain") && !module.startsWith(":domain:") ->
                        "domain-package-outside-domain-module"
                    ".data." in packageName && !module.startsWith(":data:") ->
                        "data-package-outside-data-module"
                    packageName.endsWith(".data") && !module.startsWith(":data:") ->
                        "data-package-outside-data-module"
                    else -> null
                } ?: return@mapNotNull null

                val isAllowed = architectureExceptions.any { exception ->
                    exception.matches(sourceKey, boundary)
                }
                if (isAllowed) {
                    null
                } else {
                    "$sourceKey package $packageName ($boundary)"
                }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Production *.domain.* and *.data.* packages must live in their owning module families unless explicitly allowlisted.")
                appendLine("Allowlist entries must name an owner, reason and removal plan so legacy package debt stays visible:")
                architectureExceptions
                    .filter { it.gate == Gate.PackageConvention }
                    .forEach { appendLine(it.describe()) }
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
            val buildFile = moduleDir(module).resolve("build.gradle.kts")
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

    private fun productionKotlinFiles(module: String): List<File> {
        val mainSourceDir = moduleDir(module).resolve("src/main")
        if (!mainSourceDir.exists()) return emptyList()
        return mainSourceDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
    }

    private fun productionKotlinFiles(): List<File> =
        includedModules().flatMap { module ->
            productionSourceSetDirs(module).flatMap { sourceDir ->
                sourceDir.walkTopDown()
                    .filter { it.isFile && it.extension == "kt" }
                    .toList()
            }
        }

    private fun importsIn(file: File): List<String> =
        importPattern.findAll(file.readText())
            .map { it.groupValues[1] }
            .toList()

    private fun packageNameIn(file: File): String? =
        packagePattern.find(file.readText())?.groupValues?.get(1)

    private fun domainPurityViolation(importedPackage: String): String? =
        when {
            importedPackage.startsWith("android.") -> "domain-must-not-import-android-framework"
            importedPackage.startsWith("androidx.room.") -> "domain-must-not-import-room"
            importedPackage.startsWith("androidx.compose.") -> "domain-must-not-import-compose"
            importedPackage.startsWith("dagger.hilt.") -> "domain-must-not-import-hilt"
            importedPackage.startsWith("dagger.") -> "domain-must-not-import-dagger"
            else -> null
        }

    private fun moduleDir(module: String): File =
        rootDir.resolve(module.removePrefix(":").replace(":", File.separator))

    private fun productionSourceSetDirs(module: String): List<File> =
        listOf("main", "release")
            .map { sourceSet -> moduleDir(module).resolve("src/$sourceSet") }
            .filter { it.exists() }

    private fun moduleFor(file: File): String =
        includedModules()
            .map { module -> module to moduleDir(module) }
            .filter { (_, dir) -> file.toPath().startsWith(dir.toPath()) }
            .maxByOrNull { (_, dir) -> dir.path.length }
            ?.first
            ?: error("No included module found for ${file.invariantSeparatorsPath}")

    private fun File.sourceKey(): String =
        relativeTo(rootDir).invariantSeparatorsPath

    private fun String.isProductionConfiguration(): Boolean {
        val lower = lowercase()
        return "test" !in lower && !lower.startsWith("debug")
    }

    private data class ModuleDependency(
        val source: String,
        val target: String,
    )

    private data class ForbiddenSourcePattern(
        val id: String,
        val regex: Regex,
        val reason: String,
    )

    private data class ArchitectureException(
        val gate: Gate,
        val sourceKey: String,
        val patternId: String,
        val owner: String,
        val reason: String,
        val removalPlan: String,
    ) {
        fun matches(sourceKey: String, patternId: String): Boolean =
            this.sourceKey == sourceKey && this.patternId == patternId

        fun describe(): String =
            "- $sourceKey [$patternId], owner=$owner, reason=$reason, removalPlan=$removalPlan"
    }

    private enum class Gate {
        FeatureViewModelPlatformBoundary,
        PackageConvention,
    }

    private companion object {
        val rootDir: File = File("..").canonicalFile
        val includePattern = Regex("""include\("(:[^"]+)"\)""")
        val dependencyPattern = Regex("""(\w+)\(project\("(:[^"]+)"\)\)""")
        val importPattern = Regex("""^\s*import\s+([A-Za-z0-9_.*]+)""", RegexOption.MULTILINE)
        val packagePattern = Regex("""^\s*package\s+([A-Za-z0-9_.]+)""", RegexOption.MULTILINE)
        val releaseEntitlementBypassPatterns = listOf(
            ForbiddenSourcePattern(
                id = "fake-purchase-manager",
                regex = Regex("""\bFakePurchaseManager\b"""),
                reason = "fake purchase manager in production",
            ),
            ForbiddenSourcePattern(
                id = "manual-pro-status-mutation",
                regex = Regex("""\bsetProStatus\s*\("""),
                reason = "manual Pro status mutation in production",
            ),
            ForbiddenSourcePattern(
                id = "hardcoded-pro-flow",
                regex = Regex("""\bisProUnlockedFlow\s*=\s*flowOf\s*\(\s*true\s*\)"""),
                reason = "hardcoded Pro entitlement",
            ),
            ForbiddenSourcePattern(
                id = "commented-pro-bypass",
                regex = Regex("""\breturn\s+true\s*//\s*pro""", RegexOption.IGNORE_CASE),
                reason = "commented Pro bypass",
            ),
        )
        val featureViewModelBoundaryPatterns = listOf(
            ForbiddenSourcePattern(
                id = "android-context",
                regex = Regex("""\bandroid\.content\.Context\b|\bContext\b"""),
                reason = "ViewModel directly owns Android Context",
            ),
            ForbiddenSourcePattern(
                id = "content-resolver",
                regex = Regex("""\bContentResolver\b|\bcontentResolver\b"""),
                reason = "ViewModel directly owns ContentResolver access",
            ),
            ForbiddenSourcePattern(
                id = "bitmap-factory",
                regex = Regex("""\bBitmapFactory\b"""),
                reason = "ViewModel directly decodes bitmaps",
            ),
            ForbiddenSourcePattern(
                id = "java-file",
                regex = Regex("""\bjava\.io\.File\b|\bFile\s*\("""),
                reason = "ViewModel directly owns File APIs",
            ),
            ForbiddenSourcePattern(
                id = "raw-uri",
                regex = Regex("""\bandroid\.net\.Uri\b|\bUri\b"""),
                reason = "ViewModel directly handles raw Uri values",
            ),
            ForbiddenSourcePattern(
                id = "raw-path-api",
                regex = Regex("""\b(filePath|absolutePath|canonicalPath)\b"""),
                reason = "ViewModel directly handles raw file path values",
            ),
        )
        val architectureExceptions = listOf(
            ArchitectureException(
                gate = Gate.FeatureViewModelPlatformBoundary,
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt",
                patternId = "android-context",
                owner = "Stage 3 P1b Scan use-case ownership",
                reason = "legacy scan/import hotspot still resolves SAF display names and MIME type in the ViewModel",
                removalPlan = "move scan/import commit and SAF lookup orchestration into CommitScannedDocumentUseCase",
            ),
            ArchitectureException(
                gate = Gate.FeatureViewModelPlatformBoundary,
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt",
                patternId = "content-resolver",
                owner = "Stage 3 P1b Scan use-case ownership",
                reason = "legacy scan/import hotspot still resolves SAF display names and MIME type in the ViewModel",
                removalPlan = "move scan/import commit and SAF lookup orchestration into CommitScannedDocumentUseCase",
            ),
            ArchitectureException(
                gate = Gate.FeatureViewModelPlatformBoundary,
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt",
                patternId = "raw-path-api",
                owner = "Stage 3 P1b Scan use-case ownership",
                reason = "legacy scan/import hotspot still sequences secure storage, cleanup fallback and OCR enqueue from the ViewModel",
                removalPlan = "move PDF path sequencing behind CommitScannedDocumentUseCase typed results",
            ),
            ArchitectureException(
                gate = Gate.FeatureViewModelPlatformBoundary,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentViewModel.kt",
                patternId = "bitmap-factory",
                owner = "Stage 3 P1c Signature use-case ownership",
                reason = "legacy signing hotspot still decodes signature/page previews in the ViewModel",
                removalPlan = "move preview loading into LoadSigningSessionUseCase or a platform image contract",
            ),
            ArchitectureException(
                gate = Gate.FeatureViewModelPlatformBoundary,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentViewModel.kt",
                patternId = "raw-path-api",
                owner = "Stage 3 P1c Signature use-case ownership",
                reason = "legacy signing hotspot still passes saved signature paths and signed-copy paths through the ViewModel",
                removalPlan = "move signed-copy save orchestration behind SaveSignedCopyUseCase typed results",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/domain/export/SavePdfToDestinationUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "legacy app-owned export use case remains in a domain-named package while it still depends on Android SAF writer plumbing",
                removalPlan = "move to an app/data export boundary when export ownership is split",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/DocumentAnalyzer.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Smart Recognition runtime boundary",
                reason = "Android/debug model adapter package mirrors the domain intelligence package for current DI/runtime compatibility",
                removalPlan = "move Android model runtime adapters to a data/platform package if the model graduates beyond shadow/debug usage",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/domain/migration/MigrateExistingDocumentStorageUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "legacy app-owned storage migration use case remains in a domain-named package while app owns worker orchestration",
                removalPlan = "move migration orchestration behind the documents data/platform boundary when migration ownership is split",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/export/SafPdfDestinationWriter.kt",
                patternId = "data-package-outside-data-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "legacy app-owned SAF export adapter remains in a data-named package while export wiring stays in the app composition root",
                removalPlan = "move to a data/export module or app platform adapter package with the export split",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/DocumentReminderWorker.kt",
                patternId = "data-package-outside-data-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "legacy app-owned WorkManager entrypoint remains in a data-named package for manifest/Hilt wiring",
                removalPlan = "move reminder worker adapters to data/documents or an app worker package with explicit bindings",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/DocumentStorageMigrationWorker.kt",
                patternId = "data-package-outside-data-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "legacy app-owned WorkManager entrypoint remains in a data-named package for manifest/Hilt wiring",
                removalPlan = "move storage migration worker adapter to data/documents or an app worker package with explicit bindings",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/WorkManagerDocumentStorageMigrationScheduler.kt",
                patternId = "data-package-outside-data-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "legacy app-owned WorkManager scheduler remains in a data-named package for migration wiring",
                removalPlan = "move scheduler adapter to data/documents or an app worker package with explicit bindings",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/WorkManagerReminderScheduler.kt",
                patternId = "data-package-outside-data-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "legacy app-owned WorkManager scheduler remains in a data-named package for reminder wiring",
                removalPlan = "move scheduler adapter to data/documents or an app worker package with explicit bindings",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "data backup still owns Android/platform restore orchestration under a legacy domain package",
                removalPlan = "move platform-operational backup use cases into backup.data or backup.data.usecase",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/domain/PreviewAutoRestoreUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "data backup still owns Android/platform restore orchestration under a legacy domain package",
                removalPlan = "move platform-operational backup use cases into backup.data or backup.data.usecase",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/domain/RunAutoBackupUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "data backup still owns Android/platform backup orchestration under a legacy domain package",
                removalPlan = "move platform-operational backup use cases into backup.data or backup.data.usecase",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/domain/RunAutoRestoreUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "data backup still owns Android/platform restore orchestration under a legacy domain package",
                removalPlan = "move platform-operational backup use cases into backup.data or backup.data.usecase",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/domain/RunEncryptedBackupUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "data backup still owns Android/platform backup orchestration under a legacy domain package",
                removalPlan = "move platform-operational backup use cases into backup.data or backup.data.usecase",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/domain/RunEncryptedRestoreUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "data backup still owns Android/platform restore orchestration under a legacy domain package",
                removalPlan = "move platform-operational backup use cases into backup.data or backup.data.usecase",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/domain/RunManualBackupUseCase.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "data backup still owns Android/platform backup orchestration under a legacy domain package",
                removalPlan = "move platform-operational backup use cases into backup.data or backup.data.usecase",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/DocumentShareMapping.kt",
                patternId = "domain-package-outside-domain-module",
                owner = "UI document contract cleanup",
                reason = "shared UI contract mapper currently uses a legacy domain model package for binary compatibility",
                removalPlan = "move to documents.ui package with a compatibility import cleanup when document contracts are touched",
            ),
        )
    }
}
