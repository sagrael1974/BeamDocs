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
                appendLine("No production dependency exceptions beyond the documented core-to-domain boundary are allowed.")
                appendLine("Accepted core -> domain exceptions:")
                coreToDomainDependencyExceptions.forEach { appendLine(it.describe()) }
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    @Test
    fun coreToDomainDependencyExceptionsAreDocumented() {
        val undocumentedExceptions = coreToDomainDependencyExceptions.filter { exception ->
            exception.owner.isBlank() || exception.reason.isBlank() || exception.removalPlan.isBlank()
        }

        assertTrue(
            "Core-to-domain dependency exceptions must name an owner, reason and removal plan: $undocumentedExceptions",
            undocumentedExceptions.isEmpty(),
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

    /**
     * The shell composes document routes; it does not reach into their internals. Shared UI the
     * shell genuinely needs — selection chrome, the bulk action bar — belongs in
     * `:ui:document-contract`, and a route's own state holders stay owned by the feature.
     *
     * Zero baseline on purpose: the seam was closed in one slice, so any new entry here is a
     * regression rather than inherited debt.
     */
    @Test
    fun appProductionSourcesImportDocumentListRouteEntryPointsOnly() {
        val violations = productionKotlinFiles(":app")
            .flatMap { file ->
                importsIn(file)
                    .filter { importedName -> importedName.startsWith(DOCUMENT_LIST_PACKAGE) }
                    .filterNot { importedName -> importedName in documentListRouteEntryPoints }
                    .map { importedName -> "${file.sourceKey()} imports $importedName" }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine(":app may import document list route entry points only:")
                documentListRouteEntryPoints.sorted().forEach { appendLine("- $it") }
                appendLine("Shared chrome belongs in :ui:document-contract; state holders stay in the feature.")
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
    fun productionSourcesDoNotImportMaterialIcons() {
        val violations = productionKotlinFiles()
            .flatMap { file ->
                importsIn(file)
                    .filter { importedPackage ->
                        importedPackage.startsWith("androidx.compose.material.icons")
                    }
                    .map { importedPackage ->
                        "${file.sourceKey()} imports $importedPackage"
                    }
            }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Production Compose UI must use BeamIcons instead of Material Icons.")
                appendLine("If a temporary exception is ever approved, document it and add an explicit allowlist here.")
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    @Test
    fun featureProductionSourcesDoNotOwnPlatformOrRawFileBoundariesBeyondBaseline() {
        val actual = includedModules()
            .filter { it.startsWith(":feature:") }
            .flatMap { module ->
                productionKotlinFiles(module)
                    .flatMap { file ->
                        val sourceKey = file.sourceKey()
                        featurePlatformBoundaryPatterns
                            .filter { pattern -> pattern.regex.containsMatchIn(file.readText()) }
                            .map { pattern ->
                                FeaturePlatformBoundaryViolation(
                                    sourceKey = sourceKey,
                                    patternId = pattern.id,
                                    reason = pattern.reason,
                                )
                            }
                    }
            }
            .map(FeaturePlatformBoundaryViolation::baselineLine)
            .toSortedSet()
        val expected = featurePlatformBoundaryBaseline
            .flatMap(FeaturePlatformBoundaryBaseline::baselineLines)
            .toSortedSet()
        val added = actual - expected
        val removed = expected - actual

        assertTrue(
            buildString {
                appendLine("Feature production sources must not grow platform/storage workflow boundaries.")
                appendLine("Move Context, ContentResolver, BitmapFactory, direct File/raw path APIs and raw Uri handling behind core/data contracts.")
                appendLine("Existing hotspots are a shrinking baseline and must name an owner, reason and removal plan:")
                featurePlatformBoundaryBaseline.forEach { appendLine(it.describe()) }
                if (added.isNotEmpty()) {
                    appendLine("New platform boundary violations:")
                    added.forEach { appendLine(it) }
                }
                if (removed.isNotEmpty()) {
                    appendLine("Resolved baseline entries to remove:")
                    removed.forEach { appendLine(it) }
                }
            },
            added.isEmpty() && removed.isEmpty(),
        )
    }

    @Test
    fun featurePlatformBoundaryBaselineEntriesAreDocumented() {
        val undocumented = featurePlatformBoundaryBaseline.filter { entry ->
            entry.owner.isBlank() || entry.reason.isBlank() || entry.removalPlan.isBlank() || entry.patternIds.isEmpty()
        }

        assertTrue(
            "Feature platform boundary baseline entries must name patterns, an owner, reason and removal plan: $undocumented",
            undocumented.isEmpty(),
        )
    }

    @Test
    fun composeScreenFilesStayWithinSizeLimitBeyondBaseline() {
        assertSizeGateMatchesBaseline(
            gate = SizeGate.ComposeScreenFile,
            actual = productionKotlinFiles()
                .filter(::isComposeScreenFile)
                .filter { file -> file.lineCount() > MAX_FILE_LINES }
                .map { file ->
                    SizeGateViolation(
                        gate = SizeGate.ComposeScreenFile,
                        sourceKey = file.sourceKey(),
                        subject = "file",
                        detail = "${file.lineCount()} lines (limit $MAX_FILE_LINES)",
                    )
                },
            heading = "Compose screen and route files must stay within $MAX_FILE_LINES lines.",
        )
    }

    @Test
    fun viewModelsStayWithinSizeLimitBeyondBaseline() {
        assertSizeGateMatchesBaseline(
            gate = SizeGate.ViewModelFile,
            actual = productionKotlinFiles()
                .filter { file -> file.name.endsWith("ViewModel.kt") }
                .filter { file -> file.lineCount() > MAX_FILE_LINES }
                .map { file ->
                    SizeGateViolation(
                        gate = SizeGate.ViewModelFile,
                        sourceKey = file.sourceKey(),
                        subject = "file",
                        detail = "${file.lineCount()} lines (limit $MAX_FILE_LINES)",
                    )
                },
            heading = "ViewModels must stay within $MAX_FILE_LINES lines.",
        )
    }

    @Test
    fun injectedConstructorsStayWithinDependencyLimitBeyondBaseline() {
        assertSizeGateMatchesBaseline(
            gate = SizeGate.InjectConstructor,
            actual = analyzedProductionSources()
                .flatMap { model -> model.injectedConstructors }
                .filter { constructor -> constructor.parameterCount > MAX_INJECT_CONSTRUCTOR_PARAMETERS }
                .map { constructor ->
                    SizeGateViolation(
                        gate = SizeGate.InjectConstructor,
                        sourceKey = constructor.sourceKey,
                        subject = constructor.className,
                        detail = "${constructor.parameterCount} parameters (limit $MAX_INJECT_CONSTRUCTOR_PARAMETERS)",
                    )
                },
            heading = "@Inject constructors must stay within $MAX_INJECT_CONSTRUCTOR_PARAMETERS dependencies.",
        )
    }

    @Test
    fun composablesStayWithinSizeLimitBeyondBaseline() {
        assertSizeGateMatchesBaseline(
            gate = SizeGate.ComposableFunction,
            actual = gatedComposables()
                .filter { composable -> composable.lineCount > MAX_COMPOSABLE_LINES }
                .map { composable ->
                    SizeGateViolation(
                        gate = SizeGate.ComposableFunction,
                        sourceKey = composable.sourceKey,
                        subject = composable.name,
                        detail = "${composable.lineCount} lines (limit $MAX_COMPOSABLE_LINES)",
                    )
                },
            heading = "Single @Composable functions must stay within $MAX_COMPOSABLE_LINES lines.",
        )
    }

    @Test
    fun composablesStayWithinParameterLimitBeyondBaseline() {
        assertSizeGateMatchesBaseline(
            gate = SizeGate.ComposableParameters,
            actual = gatedComposables()
                .filter { composable -> composable.parameterCount > MAX_COMPOSABLE_PARAMETERS }
                .map { composable ->
                    SizeGateViolation(
                        gate = SizeGate.ComposableParameters,
                        sourceKey = composable.sourceKey,
                        subject = composable.name,
                        detail = "${composable.parameterCount} parameters (limit $MAX_COMPOSABLE_PARAMETERS)",
                    )
                },
            heading = "@Composable functions must stay within $MAX_COMPOSABLE_PARAMETERS parameters; " +
                "beyond that, pass a state or parameter object.",
        )
    }

    @Test
    fun sizeGateBaselineEntriesAreDocumented() {
        val undocumented = sizeGateBaseline.filter { entry ->
            entry.owner.isBlank() || entry.reason.isBlank() || entry.removalPlan.isBlank()
        }

        assertTrue(
            "Size gate baseline entries must name an owner, reason and removal plan: $undocumented",
            undocumented.isEmpty(),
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

    @Test
    fun productionPackagesAreNotSplitAcrossModulesBeyondBaseline() {
        val modulesByPackage = productionKotlinFiles()
            .mapNotNull { file ->
                val packageName = packageNameIn(file) ?: return@mapNotNull null
                packageName to moduleFor(file)
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, modules) -> modules.distinct().sorted() }

        val actual = modulesByPackage
            .filterValues { it.size > 1 }
            .map { (packageName, modules) -> "$packageName|${modules.joinToString(",")}" }
            .toSortedSet()

        val expected = knownSplitPackages.map(KnownSplitPackage::baselineLine).toSortedSet()
        val added = actual - expected
        val removed = expected - actual

        assertTrue(
            buildString {
                appendLine("Split packages break `internal` as a boundary and defeat package-to-layer inference.")
                appendLine("A package must be declared in exactly one module unless it is listed below with an owner and a removal plan.")
                appendLine("Known split-package debt:")
                knownSplitPackages.forEach { appendLine(it.describe()) }
                if (added.isNotEmpty()) {
                    appendLine("New split packages:")
                    added.forEach { appendLine(it) }
                }
                if (removed.isNotEmpty()) {
                    appendLine("Resolved baseline entries to remove:")
                    removed.forEach { appendLine(it) }
                }
            },
            added.isEmpty() && removed.isEmpty(),
        )
    }

    @Test
    fun splitPackageBaselineEntriesAreDocumented() {
        val undocumented = knownSplitPackages.filter { entry ->
            entry.owner.isBlank() || entry.reason.isBlank() || entry.removalPlan.isBlank()
        }

        assertTrue(
            "Split-package baseline entries must name an owner, reason and removal plan: $undocumented",
            undocumented.isEmpty(),
        )
    }

    @Test
    fun includedModulesEitherShipSourcesOrAreDocumentedReservations() {
        val reserved = reservedEmptyModules.map(ReservedEmptyModule::module).toSortedSet()
        val empty = includedDependencyTargets()
            .filter { module -> kotlinSourcesIn(module).isEmpty() }
            .toSortedSet()

        val undocumented = empty - reserved
        val stale = reserved - empty

        assertTrue(
            buildString {
                appendLine("Every module in settings.gradle.kts must ship sources or be a documented reserved boundary.")
                appendLine("An undocumented empty module is indistinguishable from a leftover.")
                appendLine("Reserved boundaries:")
                reservedEmptyModules.forEach { appendLine(it.describe()) }
                if (undocumented.isNotEmpty()) {
                    appendLine("Empty modules without a documented reservation:")
                    undocumented.forEach { appendLine(it) }
                }
                if (stale.isNotEmpty()) {
                    appendLine("Reservations to remove because the module now ships sources:")
                    stale.forEach { appendLine(it) }
                }
            },
            undocumented.isEmpty() && stale.isEmpty(),
        )
    }

    @Test
    fun reservedEmptyModuleEntriesAreDocumented() {
        val undocumented = reservedEmptyModules.filter { entry ->
            entry.owner.isBlank() || entry.reason.isBlank() || entry.activationPlan.isBlank()
        }

        assertTrue(
            "Reserved empty modules must name an owner, reason and activation plan: $undocumented",
            undocumented.isEmpty(),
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
            source.startsWith(":core:") && target.startsWith(":domain:") &&
                coreToDomainDependencyExceptions.none { it.matches(source) } ->
                reasons += "core-must-not-depend-on-domain"

            target.startsWith(":test-utils:") ->
                reasons += "production-must-not-depend-on-test-utils"

            // UI contracts are the seam features reach each other through, so they must
            // stay above app wiring, data implementations and any feature themselves.
            source.startsWith(":ui:") && target.startsWith(":app") ->
                reasons += "ui-contract-must-not-depend-on-app"
            source.startsWith(":ui:") && target.startsWith(":data:") ->
                reasons += "ui-contract-must-not-depend-on-data"
            source.startsWith(":ui:") && target.startsWith(":feature:") ->
                reasons += "ui-contract-must-not-depend-on-feature"
        }

        return reasons
    }

    private fun projectDependencies(): List<ModuleDependency> {
        val dependencyTargets = includedDependencyTargets()
        return includedModules().flatMap { module ->
            val buildFile = moduleDir(module).resolve("build.gradle.kts")
            if (!buildFile.exists()) return@flatMap emptyList()

            dependencyPattern.findAll(buildFile.readText())
                .mapNotNull { match ->
                    val configuration = match.groupValues[1]
                    val target = match.groupValues[2]
                    if (!configuration.isProductionConfiguration()) return@mapNotNull null
                    if (target !in dependencyTargets) return@mapNotNull null
                    ModuleDependency(source = module, target = target)
                }
                .toList()
        }
    }

    private fun includedModules(): List<String> =
        includedDependencyTargets()
            .filterNot { it.startsWith(":test-utils:") }

    private fun includedDependencyTargets(): List<String> =
        includePattern.findAll(rootDir.resolve("settings.gradle.kts").readText())
            .map { it.groupValues[1] }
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

    private fun kotlinSourcesIn(module: String): List<File> {
        val sourceRoot = moduleDir(module).resolve("src")
        if (!sourceRoot.isDirectory) return emptyList()
        return sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
    }

    private fun isComposeScreenFile(file: File): Boolean =
        (file.name.endsWith("Screen.kt") || file.name.endsWith("Route.kt")) &&
            "@Composable" in file.readText()

    private fun File.lineCount(): Int = useLines { lines -> lines.count() }

    /**
     * Parsed once per test class run; PSI parsing every production source is the expensive step in
     * these gates.
     */
    private fun analyzedProductionSources(): List<KotlinSourceModel> = analyzedSources

    /**
     * `@Preview` composables are parsed so the analyzer has no blind spot, but they are excluded
     * from the size limits, per the AGENTS.md exclusion for previews and fixtures.
     */
    private fun gatedComposables(): List<ComposableDeclaration> =
        analyzedProductionSources()
            .flatMap { model -> model.composables }
            .filterNot { composable -> composable.isPreview }

    private fun assertSizeGateMatchesBaseline(
        gate: SizeGate,
        actual: List<SizeGateViolation>,
        heading: String,
    ) {
        val actualLines = actual.map(SizeGateViolation::baselineLine).toSortedSet()
        val expectedLines = sizeGateBaseline
            .filter { entry -> entry.gate == gate }
            .map(SizeGateBaseline::baselineLine)
            .toSortedSet()
        val added = actualLines - expectedLines
        val removed = expectedLines - actualLines

        assertTrue(
            buildString {
                appendLine(heading)
                appendLine("Existing violations are a shrinking baseline and must name an owner, reason and removal plan:")
                sizeGateBaseline
                    .filter { entry -> entry.gate == gate }
                    .forEach { entry -> appendLine(entry.describe()) }
                if (added.isNotEmpty()) {
                    appendLine("New violations:")
                    actual.filter { violation -> violation.baselineLine in added }
                        .sortedBy(SizeGateViolation::baselineLine)
                        .forEach { violation -> appendLine(violation.describe()) }
                }
                if (removed.isNotEmpty()) {
                    appendLine("Resolved baseline entries to remove:")
                    removed.forEach { line -> appendLine(line) }
                }
            },
            added.isEmpty() && removed.isEmpty(),
        )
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
            importedPackage.startsWith("androidx.") -> "domain-must-not-import-androidx"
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

    private data class FeaturePlatformBoundaryViolation(
        val sourceKey: String,
        val patternId: String,
        val reason: String,
    ) {
        val baselineLine: String = "$sourceKey|$patternId"
    }

    private data class FeaturePlatformBoundaryBaseline(
        val sourceKey: String,
        val patternIds: Set<String>,
        val owner: String,
        val reason: String,
        val removalPlan: String,
    ) {
        val baselineLines: Set<String> = patternIds.mapTo(sortedSetOf()) { patternId -> "$sourceKey|$patternId" }

        fun describe(): String =
            "- $sourceKey [${patternIds.sorted().joinToString()}], owner=$owner, reason=$reason, removalPlan=$removalPlan"
    }

    private enum class SizeGate {
        ComposeScreenFile,
        ViewModelFile,
        InjectConstructor,
        ComposableFunction,
        ComposableParameters,
    }

    private data class SizeGateViolation(
        val gate: SizeGate,
        val sourceKey: String,
        val subject: String,
        val detail: String,
    ) {
        val baselineLine: String = "$sourceKey|$subject"

        fun describe(): String = "- $baselineLine ($detail)"
    }

    private data class SizeGateBaseline(
        val gate: SizeGate,
        val sourceKey: String,
        val subject: String,
        val owner: String,
        val reason: String,
        val removalPlan: String,
    ) {
        val baselineLine: String = "$sourceKey|$subject"

        fun describe(): String =
            "- $baselineLine, owner=$owner, reason=$reason, removalPlan=$removalPlan"
    }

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

    private data class KnownSplitPackage(
        val packageName: String,
        val modules: List<String>,
        val owner: String,
        val reason: String,
        val removalPlan: String,
    ) {
        val baselineLine: String = "$packageName|${modules.joinToString(",")}"

        fun describe(): String =
            "- $baselineLine, owner=$owner, reason=$reason, removalPlan=$removalPlan"
    }

    private data class ReservedEmptyModule(
        val module: String,
        val owner: String,
        val reason: String,
        val activationPlan: String,
    ) {
        fun describe(): String =
            "- $module, owner=$owner, reason=$reason, activationPlan=$activationPlan"
    }

    private data class CoreToDomainDependencyException(
        val source: String,
        val owner: String,
        val reason: String,
        val removalPlan: String,
    ) {
        fun matches(source: String): Boolean = this.source == source

        fun describe(): String =
            "- $source -> :domain:*, owner=$owner, reason=$reason, removalPlan=$removalPlan"
    }

    private enum class Gate {
        PackageConvention,
    }

    private companion object {
        val rootDir: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { directory -> directory.parentFile }
            .filterNotNull()
            .first { directory -> directory.resolve("settings.gradle.kts").isFile }
        val includePattern = Regex("""include\("(:[^"]+)"\)""")
        val dependencyPattern = Regex("""(\w+)\(project\("(:[^"]+)"\)\)""")
        val importPattern = Regex("""^\s*import\s+([A-Za-z0-9_.*]+)""", RegexOption.MULTILINE)
        val packagePattern = Regex("""^\s*package\s+([A-Za-z0-9_.]+)""", RegexOption.MULTILINE)
        /**
         * JUnit builds a fresh test instance per method, so the PSI parse is cached here and shared
         * by both composable gates and the constructor gate. The walker is stateless, hence the
         * throwaway instance rather than a duplicated file walk.
         */
        val analyzedSources: List<KotlinSourceModel> by lazy {
            ModuleDependencyDirectionTest().productionKotlinFiles().map { file ->
                KotlinSourceAnalyzer.analyze(
                    sourceKey = file.relativeTo(rootDir).invariantSeparatorsPath,
                    source = file.readText(),
                )
            }
        }
        const val DOCUMENT_LIST_PACKAGE = "com.rafaelpaula.beamdocs.documents.ui.list"
        val documentListRouteEntryPoints = setOf(
            "$DOCUMENT_LIST_PACKAGE.DocumentsRoute",
            "$DOCUMENT_LIST_PACKAGE.DocumentsTopLevelMode",
            "$DOCUMENT_LIST_PACKAGE.DocumentsViewModel",
        )
        const val MAX_FILE_LINES = 400
        const val MAX_INJECT_CONSTRUCTOR_PARAMETERS = 8
        const val MAX_COMPOSABLE_LINES = 120
        const val MAX_COMPOSABLE_PARAMETERS = 8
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
        val featurePlatformBoundaryPatterns = listOf(
            ForbiddenSourcePattern(
                id = "android-context",
                regex = Regex("""\bandroid\.content\.Context\b|\bContext\b"""),
                reason = "feature source directly owns Android Context",
            ),
            ForbiddenSourcePattern(
                id = "content-resolver",
                regex = Regex("""\bContentResolver\b|\bcontentResolver\b"""),
                reason = "feature source directly owns ContentResolver access",
            ),
            ForbiddenSourcePattern(
                id = "bitmap-factory",
                regex = Regex("""\bBitmapFactory\b"""),
                reason = "feature source directly decodes bitmaps",
            ),
            ForbiddenSourcePattern(
                id = "java-file",
                regex = Regex("""\bjava\.io\.File\b|\bFile\s*\("""),
                reason = "feature source directly owns File APIs",
            ),
            ForbiddenSourcePattern(
                id = "raw-uri",
                regex = Regex("""\bandroid\.net\.Uri\b|\bUri\b"""),
                reason = "feature source directly handles raw Uri values",
            ),
            ForbiddenSourcePattern(
                id = "raw-path-api",
                regex = Regex("""\b(filePath|absolutePath|canonicalPath)\b"""),
                reason = "feature source directly handles raw file path values",
            ),
        )
        val featurePlatformBoundaryBaseline = listOf(
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/CreateA4CopyUseCase.kt",
                patternIds = setOf("raw-path-api"),
                owner = "Document storage boundary",
                reason = "the existing A4-copy adapter still names a file-path value while it bridges the document feature to storage",
                removalPlan = "replace the adapter's file-path input with a core:storage logical document contract during the document storage split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/FinalPreSaveHeaderRecognitionUseCase.kt",
                patternIds = setOf("raw-path-api"),
                owner = "Pre-save OCR boundary",
                reason = "the existing final header-recognition adapter still carries a file-path value for the local renderer",
                removalPlan = "move the renderer-facing adapter behind the OCR/storage boundary when pre-save recognition is split from the feature",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/ResolvedThumbnail.kt",
                patternIds = setOf("java-file"),
                owner = "Document thumbnail boundary",
                reason = "the presentation model still exposes a File-backed thumbnail while the storage handoff is being narrowed",
                removalPlan = "replace the File-backed thumbnail representation with a core:storage presentation contract in the thumbnail follow-up",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfPageWarmupCoordinator.kt",
                patternIds = setOf("android-context"),
                owner = "PDF viewer platform boundary",
                reason = "the existing coordinator needs Context to warm the local PDF renderer",
                removalPlan = "move renderer warmup behind the core:storage coordinator once the remaining viewer platform seam is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerRoute.kt",
                patternIds = setOf("android-context"),
                owner = "PDF viewer route boundary",
                reason = "the route still reads Context for viewer-specific Android integration",
                removalPlan = "extract the Android viewer integration behind a route contract when PdfViewerRoute is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                patternIds = setOf("android-context"),
                owner = "Post-scan screen split",
                reason = "the oversized post-scan screen still uses Context for a presentation-side Android integration",
                removalPlan = "move the integration into a dedicated post-scan host as part of the planned screen split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/StagedPreSaveHeaderRecognitionUseCase.kt",
                patternIds = setOf("raw-path-api"),
                owner = "Pre-save OCR boundary",
                reason = "the staged header-recognition adapter still carries a file-path value for the local renderer",
                removalPlan = "move the renderer-facing adapter behind the OCR/storage boundary when staged recognition is split from the feature",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/cleanup/AndroidPdfScanEnhancer.kt",
                patternIds = setOf("java-file", "raw-path-api"),
                owner = "Scan PDF cleanup boundary",
                reason = "the existing Android scan enhancer performs local file cleanup directly",
                removalPlan = "move scan PDF cleanup behind a core:storage or data adapter when the scan feature's Android implementation boundary is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/cleanup/PdfCleanupRenderer.kt",
                patternIds = setOf("java-file"),
                owner = "Scan PDF cleanup boundary",
                reason = "the existing cleanup renderer allocates local files directly",
                removalPlan = "move PDF cleanup rendering behind a core:storage adapter when scan cleanup is extracted from the feature",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/cleanup/ScanCleanupResult.kt",
                patternIds = setOf("raw-path-api"),
                owner = "Scan PDF cleanup boundary",
                reason = "the cleanup result still names an internal file-path field",
                removalPlan = "replace the result's raw path with a privacy-safe storage reference alongside the scan cleanup adapter split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/optimization/AndroidScanPdfOptimizer.kt",
                patternIds = setOf("java-file", "raw-path-api"),
                owner = "Scan PDF optimization boundary",
                reason = "the existing Android optimizer owns local file operations and path state",
                removalPlan = "move scan PDF optimization behind a core:storage or data adapter when the feature's Android implementation boundary is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/optimization/ScanPdfOptimizationPolicy.kt",
                patternIds = setOf("java-file"),
                owner = "Scan PDF optimization boundary",
                reason = "the optimization policy still accepts a File-backed input contract",
                removalPlan = "replace the File-backed policy input with a storage contract during the scan optimization boundary split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/optimization/ScanPdfOptimizer.kt",
                patternIds = setOf("raw-path-api"),
                owner = "Scan PDF optimization boundary",
                reason = "the optimizer contract still exposes a raw file-path field",
                removalPlan = "replace the raw path with a privacy-safe storage reference during the scan optimization boundary split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/usecase/CreatePendingScanSessionUseCase.kt",
                patternIds = setOf("android-context", "content-resolver", "java-file", "raw-path-api"),
                owner = "Pending scan session boundary",
                reason = "the existing use case coordinates Android scanner input and local staged-file work",
                removalPlan = "move Android and storage details behind a platform adapter when pending-session creation is split from scan orchestration",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsPrivacyScreen.kt",
                patternIds = setOf("android-context", "raw-uri"),
                owner = "Privacy settings platform integration",
                reason = "the privacy screen still opens an Android settings destination from Compose",
                removalPlan = "route Android settings launch through a dedicated app-shell effect when the Settings route host is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsScreen.kt",
                patternIds = setOf("android-context", "raw-uri"),
                owner = "Settings route platform integration",
                reason = "the Settings route still opens Android settings destinations from Compose",
                removalPlan = "route Android settings launches through a dedicated app-shell effect when the Settings route host is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsSharedComponents.kt",
                patternIds = setOf("android-context", "raw-uri"),
                owner = "Settings route platform integration",
                reason = "shared Settings controls still open Android settings destinations directly",
                removalPlan = "move Android destination launching to the Settings route host when shared controls are narrowed",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SignatureSettingsScreen.kt",
                patternIds = setOf("android-context", "raw-uri"),
                owner = "Signature settings platform integration",
                reason = "the signature settings screen still opens an Android settings destination from Compose",
                removalPlan = "route Android settings launch through a dedicated app-shell effect when the signature settings host is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/usecase/LoadSavedSignatureBitmapUseCase.kt",
                patternIds = setOf("bitmap-factory"),
                owner = "Saved signature storage boundary",
                reason = "the feature use case still decodes the local saved signature bitmap directly",
                removalPlan = "move bitmap decoding behind the saved-signature platform repository during the signature data-boundary split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/usecase/LoadSigningSessionUseCase.kt",
                patternIds = setOf("bitmap-factory"),
                owner = "Signing render boundary",
                reason = "the signing session loader still decodes a local bitmap directly",
                removalPlan = "move page bitmap decoding behind the signing platform adapter when signing rendering is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/usecase/RenderSigningPageUseCase.kt",
                patternIds = setOf("bitmap-factory"),
                owner = "Signing render boundary",
                reason = "the signing page renderer still decodes a local bitmap directly",
                removalPlan = "move page bitmap decoding behind the signing platform adapter when signing rendering is split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/usecase/SaveSignedCopyUseCase.kt",
                patternIds = setOf("raw-path-api"),
                owner = "Signed-copy storage boundary",
                reason = "the signed-copy use case still carries a file-path value while handing off to storage",
                removalPlan = "replace the file-path value with a privacy-safe storage reference during the signed-copy data-boundary split",
            ),
            FeaturePlatformBoundaryBaseline(
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/usecase/SelectSigningSignatureUseCase.kt",
                patternIds = setOf("bitmap-factory"),
                owner = "Saved signature storage boundary",
                reason = "the signature selector still decodes the local saved signature bitmap directly",
                removalPlan = "move bitmap decoding behind the saved-signature platform repository during the signature data-boundary split",
            ),
        )
        val sizeGateBaseline = listOf(
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui/PaywallScreen.kt",
                subject = "file",
                owner = "Paywall screen structure",
                reason = "the existing Compose screen bundles the current paywall states and purchase affordances",
                removalPlan = "split cohesive paywall sections before extending the screen",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsRoute.kt",
                subject = "file",
                owner = "Documents route structure",
                reason = "the existing route still owns multiple top-level document entry states",
                removalPlan = "extract cohesive route hosts before extending the route",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt",
                subject = "file",
                owner = "Documents screen structure",
                reason = "the existing screen still hosts several document-list presentation variants",
                removalPlan = "split cohesive list sections before extending the screen",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerRoute.kt",
                subject = "file",
                owner = "PDF viewer route structure",
                reason = "the existing route combines viewer state, Android integration and presentation wiring",
                removalPlan = "extract the viewer host and presentation sections before extending the route",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                subject = "file",
                owner = "Post-scan screen structure",
                reason = "the existing screen still contains the unsplit post-scan review body",
                removalPlan = "complete the planned post-scan body split before extending the screen",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewSessionRoute.kt",
                subject = "file",
                owner = "Post-scan route structure",
                reason = "the existing route coordinates the pending-session review entry states",
                removalPlan = "extract cohesive route hosts before extending the route",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsScreen.kt",
                subject = "file",
                owner = "Backup settings screen structure",
                reason = "the existing screen contains multiple backup and restore presentation flows",
                removalPlan = "move backup-specific UI to its reserved feature boundary before extending the screen",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsScreen.kt",
                subject = "file",
                owner = "Settings screen structure",
                reason = "the existing screen still aggregates several Settings entry sections",
                removalPlan = "extract cohesive Settings sections before extending the screen",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/WelcomeValueScreen.kt",
                subject = "file",
                owner = "Settings onboarding structure",
                reason = "the existing onboarding screen contains multiple value and setup states",
                removalPlan = "split cohesive onboarding sections before extending the screen",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposeScreenFile,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt",
                subject = "file",
                owner = "Signing screen structure",
                reason = "the existing signing screen is the remaining unplanned oversized Compose surface",
                removalPlan = "write and execute a dedicated signing-screen split before extending the screen",
            ),
            SizeGateBaseline(
                gate = SizeGate.ViewModelFile,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt",
                subject = "file",
                owner = "Document detail state split",
                reason = "the existing ViewModel coordinates document state, enrichment and review actions",
                removalPlan = "extract cohesive detail responsibilities until the ViewModel is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.ViewModelFile,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsViewModel.kt",
                subject = "file",
                owner = "Documents list state split",
                reason = "the existing ViewModel coordinates multiple document-list and folder entry states",
                removalPlan = "extract cohesive list and folder responsibilities until the ViewModel is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.ViewModelFile,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerViewModel.kt",
                subject = "file",
                owner = "PDF viewer state split",
                reason = "the existing ViewModel still contains viewer state and local page coordination",
                removalPlan = "extract viewer loading and presentation responsibilities until the ViewModel is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.ViewModelFile,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewSessionViewModel.kt",
                subject = "file",
                owner = "Post-scan state split",
                reason = "the existing ViewModel still coordinates the pending-session review workflow",
                removalPlan = "extract cohesive post-scan workflow responsibilities until the ViewModel is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.ViewModelFile,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsViewModel.kt",
                subject = "file",
                owner = "Settings state split",
                reason = "the existing ViewModel aggregates general, privacy, backup and signature Settings state",
                removalPlan = "complete the Settings state split before extending the ViewModel",
            ),
            SizeGateBaseline(
                gate = SizeGate.ViewModelFile,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentViewModel.kt",
                subject = "file",
                owner = "Signing state split",
                reason = "the existing ViewModel coordinates signing-session state and placement actions",
                removalPlan = "extract cohesive signing state responsibilities until the ViewModel is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.InjectConstructor,
                sourceKey = "data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/worker/OcrWorkProcessor.kt",
                subject = "OcrWorkProcessor",
                owner = "OCR worker orchestration",
                reason = "the existing processor coordinates the current OCR worker dependencies",
                removalPlan = "extract cohesive OCR worker collaborators until the constructor is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.InjectConstructor,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt",
                subject = "DocumentDetailViewModel",
                owner = "Document detail state split",
                reason = "the existing ViewModel coordinates several pre-existing document-detail responsibilities",
                removalPlan = "extract cohesive detail responsibilities until the constructor is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.InjectConstructor,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsViewModel.kt",
                subject = "DocumentsViewModel",
                owner = "Documents list state split",
                reason = "the existing ViewModel coordinates several pre-existing list and folder responsibilities",
                removalPlan = "extract cohesive list and folder responsibilities until the constructor is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.InjectConstructor,
                sourceKey = "feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/usecase/CreatePendingScanSessionUseCase.kt",
                subject = "CreatePendingScanSessionUseCase",
                owner = "Pending scan session boundary",
                reason = "the existing use case coordinates the current pending-session collaborators",
                removalPlan = "extract Android and storage adapters until the constructor is within the limit",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppDestinations.kt",
                subject = "BeamDocsAppNavHost",
                owner = "Navigation host split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppShellComponents.kt",
                subject = "BeamDocsBottomNavigation",
                owner = "Navigation host split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/NavGraph.kt",
                subject = "NavGraph",
                owner = "Navigation host split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailRoute.kt",
                subject = "DocumentDetailRoute",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreen.kt",
                subject = "DocumentDetailScreen",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailActionRail.kt",
                subject = "DetailMainActionRow",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailSmartSuggestionSection.kt",
                subject = "SmartSuggestionEditSheet",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/content/DocumentDetailSuccessContent.kt",
                subject = "DocumentDetailSuccessContent",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/sheets/AddOrEditReminderSheet.kt",
                subject = "AddOrEditReminderSheet",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/sheets/DocumentDetailOverlays.kt",
                subject = "DocumentDetailOverlays",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsRoute.kt",
                subject = "DocumentsRoute",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt",
                subject = "DocumentsScreen",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/components/MoveToFolderDialog.kt",
                subject = "MoveToFolderDialog",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/FolderHubContent.kt",
                subject = "FolderHubContent",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/CreateFolderBottomSheet.kt",
                subject = "CreateFolderBottomSheet",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubRow.kt",
                subject = "FolderHubRowContent",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubSelectionBar.kt",
                subject = "FolderHubSelectionBar",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubSwipeRevealRow.kt",
                subject = "FolderHubSwipeRevealRow",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeDashboardContent.kt",
                subject = "HomeDashboardContent",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeDocumentRow.kt",
                subject = "HomeDocumentRow",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeEmptyState.kt",
                subject = "SmartSnapHero",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/DocumentViewer.kt",
                subject = "DocumentOcrPanel",
                owner = "PDF viewer split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 8)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerRoute.kt",
                subject = "PdfWorkspaceContent",
                owner = "PDF viewer split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 8)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                subject = "AddReminderSheet",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                subject = "PostScanReviewContent",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                subject = "PostScanReviewRoute",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                subject = "PostScanReviewScreen",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewSessionRoute.kt",
                subject = "PostScanReviewSessionRoute",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewSessionRoute.kt",
                subject = "PostScanReviewSessionScreen",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/components/PostScanDetailsCard.kt",
                subject = "PostScanDetailsCard",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/content/PostScanReviewFormColumn.kt",
                subject = "PostScanReviewFormColumn",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/sheets/PostScanSmartSuggestionSheet.kt",
                subject = "PostScanSmartSuggestionSheet",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsScreen.kt",
                subject = "AutoRestorePreviewSheet",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsScreen.kt",
                subject = "BackupSettingsScreen",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsScreen.kt",
                subject = "SettingsScreen",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsSharedComponents.kt",
                subject = "GroupedSettingsRow",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SignatureSettingsScreen.kt",
                subject = "SignatureSettingsScreen",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/WelcomeValueScreen.kt",
                subject = "WelcomeValueScreen",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt",
                subject = "SignContent",
                owner = "Signing screen split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 10)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt",
                subject = "SignatureOverlay",
                owner = "Signing screen split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 10)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableFunction,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt",
                subject = "SigningPage",
                owner = "Signing screen split",
                reason = "pre-existing composable predates the 120-line limit",
                removalPlan = "extract cohesive child composables until the function is within the limit (revision plan slice 10)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppDestinations.kt",
                subject = "BeamDocsAppNavHost",
                owner = "Navigation host split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppShellComponents.kt",
                subject = "BeamDocsBottomNavigation",
                owner = "Navigation host split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppShellComponents.kt",
                subject = "BeamDocsBottomNavigationItem",
                owner = "Navigation host split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppShellComponents.kt",
                subject = "BottomShellSlot",
                owner = "Navigation host split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamPremiumSurfaces.kt",
                subject = "PremiumRow",
                owner = "Core UI component API",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamPremiumSurfaces.kt",
                subject = "SearchIconButton",
                owner = "Core UI component API",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamSearchBar.kt",
                subject = "BeamSearchBar",
                owner = "Core UI component API",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailRoute.kt",
                subject = "DocumentDetailRoute",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreen.kt",
                subject = "DocumentDetailScreen",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailActionRail.kt",
                subject = "DetailDocumentControlPanel",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailActionRail.kt",
                subject = "DetailRailAction",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailOverflowSheetContent.kt",
                subject = "DetailOverflowSheetContent",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailPreviewPanel.kt",
                subject = "DetailPreviewPanel",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/content/DocumentDetailSuccessContent.kt",
                subject = "DocumentDetailSuccessContent",
                owner = "Document detail split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 6A/6B)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsRoute.kt",
                subject = "DocumentsRoute",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt",
                subject = "DocumentsScreen",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt",
                subject = "FavoritesRootContent",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsScreen.kt",
                subject = "HomeSearchResultsContent",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/components/DocumentsHeaderToolbar.kt",
                subject = "DocumentsHeaderToolbar",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/components/DocumentsList.kt",
                subject = "DocumentsList",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/components/DocumentsTopBar.kt",
                subject = "DocumentsTopBar",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/FolderHubContent.kt",
                subject = "FolderHubContent",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubRow.kt",
                subject = "FolderHubItemSurface",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubRow.kt",
                subject = "FolderHubRow",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubRow.kt",
                subject = "FolderHubRowContent",
                owner = "Folder Hub seam",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 3)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeDashboardContent.kt",
                subject = "HomeDashboardContent",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeDocumentRow.kt",
                subject = "HomeDocumentCard",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeDocumentRow.kt",
                subject = "HomeDocumentRow",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/RecentDocumentsSection.kt",
                subject = "RecentDocumentCard",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/RecentDocumentsSection.kt",
                subject = "RecentDocumentsSection",
                owner = "Documents list split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 12A)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerRoute.kt",
                subject = "PdfViewerPageItem",
                owner = "PDF viewer split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 8)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerRoute.kt",
                subject = "PdfViewerScreen",
                owner = "PDF viewer split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 8)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerRoute.kt",
                subject = "PdfWorkspaceContent",
                owner = "PDF viewer split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 8)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                subject = "PostScanReviewContent",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                subject = "PostScanReviewRoute",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt",
                subject = "PostScanReviewScreen",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewSessionRoute.kt",
                subject = "PostScanReviewSessionRoute",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/content/PostScanReviewFormColumn.kt",
                subject = "PostScanReviewFormColumn",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/sheets/PostScanDetailsSheet.kt",
                subject = "PostScanDetailsSheet",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/sheets/PostScanFolderOverlays.kt",
                subject = "PostScanFolderOverlays",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/sheets/PostScanPreviewOverlays.kt",
                subject = "PostScanPreviewOverlays",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/sheets/PostScanSmartSuggestionSheet.kt",
                subject = "PostScanSmartSuggestionSheet",
                owner = "Post-scan review split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 9)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsScreen.kt",
                subject = "BackupSettingsScreen",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsScreen.kt",
                subject = "SettingsScreen",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsSharedComponents.kt",
                subject = "GroupedSettingsRow",
                owner = "Settings route split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 11)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt",
                subject = "SignContent",
                owner = "Signing screen split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 10)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt",
                subject = "SignDocumentBody",
                owner = "Signing screen split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 10)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt",
                subject = "SigningPage",
                owner = "Signing screen split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 10)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt",
                subject = "SigningPagerPreview",
                owner = "Signing screen split",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 10)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/OcrTextViewerDialog.kt",
                subject = "DocumentTextActionToolbar",
                owner = "Document text viewer contract",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 8)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/OcrTextViewerDialog.kt",
                subject = "DocumentTextPanel",
                owner = "Document text viewer contract",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 8)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/OcrTextViewerDialog.kt",
                subject = "OcrTextViewerDialog",
                owner = "Document text viewer contract",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 8)",
            ),
            SizeGateBaseline(
                gate = SizeGate.ComposableParameters,
                sourceKey = "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/OcrTextViewerDialog.kt",
                subject = "OcrTextViewerSheetContent",
                owner = "Document text viewer contract",
                reason = "pre-existing composable predates the 8-parameter limit",
                removalPlan = "pass a state or callbacks object instead of individual parameters (revision plan slice 8)",
            ),
        )
        val architectureExceptions = listOf(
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
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/DocumentThumbnailRepairWorker.kt",
                patternId = "data-package-outside-data-module",
                owner = "Startup performance repair slice",
                reason = "app-owned Hilt WorkManager entrypoint follows existing legacy worker package while repair orchestration stays off UI startup",
                removalPlan = "move thumbnail repair worker adapter to data/documents or an app worker package with explicit bindings",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/WorkManagerDocumentThumbnailRepairScheduler.kt",
                patternId = "data-package-outside-data-module",
                owner = "Startup performance repair slice",
                reason = "app-owned WorkManager scheduler follows existing legacy worker package while ViewModel depends only on a domain contract",
                removalPlan = "move thumbnail repair scheduler adapter to data/documents or an app worker package with explicit bindings",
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
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/PendingScanSessionFinalizeWorker.kt",
                patternId = "data-package-outside-data-module",
                owner = "PendingScanSession finalization bridge",
                reason = "app-owned Hilt WorkManager entrypoint follows the existing worker package while pending scan finalization stays wired through WorkManager",
                removalPlan = "move pending-session finalization worker adapter to an app worker package with explicit bindings",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/FinalizePendingScanSessionUseCase.kt",
                patternId = "data-package-outside-data-module",
                owner = "PendingScanSession finalization bridge",
                reason = "app-owned finalization orchestration follows the existing worker package so the WorkManager entrypoint does not depend on feature UI",
                removalPlan = "move pending-session finalization orchestration behind a data/documents or app worker boundary when the worker package is split",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/WorkManagerPendingScanSessionFinalizeScheduler.kt",
                patternId = "data-package-outside-data-module",
                owner = "PendingScanSession finalization bridge",
                reason = "app-owned WorkManager scheduler follows the existing worker package while postscan depends only on the core platform contract",
                removalPlan = "move pending-session finalization scheduler adapter to an app worker package with explicit bindings",
            ),
        )
        val knownSplitPackages = listOf(
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.core.billing",
                modules = listOf(":app", ":core:common"),
                owner = "Monetization boundary",
                reason = "app still hosts billing wiring in the core billing package while the contracts live in core:common",
                removalPlan = "move the app-owned billing adapters into an app package when :app feature internals are pulled out",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.core.common",
                modules = listOf(":app", ":core:common"),
                owner = "App composition root",
                reason = "legacy app-owned helpers still declare the shared core.common package",
                removalPlan = "move the app-owned helpers to an app package when :app feature internals are pulled out",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.core.preferences",
                modules = listOf(":core:common", ":core:settings"),
                owner = "Settings contract boundary",
                reason = "settings contracts sit in core:settings while the theme and document settings contracts moved to core:common",
                removalPlan = "give core:settings its own package once the settings contract split is finished",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.core.security",
                modules = listOf(":app", ":core:security"),
                owner = "App Lock platform boundary",
                reason = "AppLockGate remains app-owned in the core.security package, mirroring the monolith baseline entry",
                removalPlan = "move the App Lock Compose gate to an app UI package when the legacy app-owned core package is split",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.documents.domain.classifier",
                modules = listOf(":domain:documents", ":domain:folders"),
                owner = "Documents domain split",
                reason = "folder classification was extracted into domain:folders but kept the documents classifier package",
                removalPlan = "rename the folders-owned classifier package when the folders domain gets its own namespace",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.documents.domain.intelligence",
                modules = listOf(":app", ":domain:documents"),
                owner = "Smart Recognition runtime boundary",
                reason = "the Android model adapter mirrors the domain intelligence package for DI/runtime compatibility",
                removalPlan = "move Android model runtime adapters to a data/platform package if the model graduates beyond shadow usage",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.documents.domain.migration",
                modules = listOf(":app", ":domain:documents"),
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "the app-owned storage migration use case remains in a domain-named package",
                removalPlan = "move migration orchestration behind the documents data/platform boundary when migration ownership is split",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.documents.domain.model",
                modules = listOf(":domain:documents", ":domain:folders", ":domain:ocr"),
                owner = "Documents domain split",
                reason = "the shared documents model package is declared by all three domain modules after the domain split",
                removalPlan = "give folders and ocr their own model packages when their domain namespaces are finalized",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.documents.domain.repository",
                modules = listOf(":domain:documents", ":domain:folders", ":domain:ocr"),
                owner = "Documents domain split",
                reason = "repository contracts for folders and ocr were extracted but kept the documents repository package",
                removalPlan = "give folders and ocr their own repository packages when their domain namespaces are finalized",
            ),
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.documents.domain.usecase",
                modules = listOf(":domain:documents", ":domain:folders"),
                owner = "Documents domain split",
                reason = "folder use cases were extracted into domain:folders but kept the documents usecase package",
                removalPlan = "give folders its own usecase package when the folders domain gets its own namespace",
            ),
        )
        val reservedEmptyModules = listOf(
            ReservedEmptyModule(
                module = ":feature:backup",
                owner = "Backup feature boundary",
                reason = "reserved boundary for a later split of backup UI/contracts out of Settings; backup UI still lives behind the Settings route",
                activationPlan = "move the backup settings route and its contracts here when the backup UI is split from :feature:settings",
            ),
            ReservedEmptyModule(
                module = ":feature:folders",
                owner = "Documents entry-point split",
                reason = "reserved boundary from modularization slice 09; the folders UI still shares DocumentsRoute/DocumentsViewModel with :feature:document",
                activationPlan = "move the folders entry point here once folder state leaves DocumentsViewModel, without introducing a feature -> feature dependency",
            ),
            ReservedEmptyModule(
                module = ":feature:home",
                owner = "Documents entry-point split",
                reason = "reserved boundary from modularization slice 09; the home UI still shares DocumentsRoute/DocumentsViewModel with :feature:document",
                activationPlan = "move the home entry point here once the shared documents state holder is split, without introducing a feature -> feature dependency",
            ),
        )
        val coreToDomainDependencyExceptions = listOf(
            CoreToDomainDependencyException(
                source = ":core:platform",
                owner = "Platform contract boundary",
                reason = "core platform exposes backup and saved-signature contracts consumed by Android-facing adapters",
                removalPlan = "split those contracts into core-owned boundaries before removing the domain dependencies",
            ),
            CoreToDomainDependencyException(
                source = ":core:settings",
                owner = "Settings contract boundary",
                reason = "core settings exposes document setting contracts to feature modules",
                removalPlan = "move document settings contracts to a core-owned boundary before removing the domain dependency",
            ),
        )
    }
}
