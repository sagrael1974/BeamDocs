package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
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

    /**
     * SEC2i-b: the scanner depends on storage, never the reverse; the reverse edge would put the
     * ML Kit library on storage's classpath. Gradle also rejects the resulting cycle, so this pins
     * the rule itself on the edge it forbids.
     */
    @Test
    fun storageMustNotDependOnTheScanner() {
        assertEquals(
            listOf("core-to-core-edge-is-reversed"),
            forbiddenDependencyReasons(ModuleDependency(source = ":core:storage", target = ":core:scanner")),
        )
        assertTrue(
            "the scanner owns its cleanup and depends on storage",
            ModuleDependency(source = ":core:scanner", target = ":core:storage") in projectDependencies(),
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
    fun coreToDomainDependencyExceptionsMatchDeclaredDependencies() {
        val declared = projectDependencies()
            .filter { it.source.startsWith(":core:") && it.target.startsWith(":domain:") }
            .map { "${it.source} -> ${it.target}" }
            .toSortedSet()
        val allowed = coreToDomainDependencyExceptions.map(CoreToDomainDependencyException::pair).toSortedSet()

        assertEquals(
            buildString {
                appendLine("Core -> domain dependencies must match the allowed pair list exactly.")
                appendLine("Allowed but no longer declared: ${allowed - declared}")
                appendLine("Declared but not allowed: ${declared - allowed}")
            },
            allowed,
            declared,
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

    /**
     * `BeamDocs_App_Flow.md` requires that deleting a document cancels its OCR work first. That rule
     * used to be re-implemented at every entry — and two of them (Detail's ordinary delete and the
     * orphan delete) simply did not implement it, which left a worker running against a document
     * that no longer existed.
     *
     * It now lives in `DeleteDocumentUseCase`, once. This test is what keeps it there: a new call
     * site that reaches for the repository directly would silently re-open the same race.
     */
    @Test
    fun documentDeletionGoesThroughTheSingleUseCase() {
        val violations = analyzedProductionSources()
            .filterNot { model -> model.sourceKey in documentDeletionOwners }
            // SAF has a deleteDocument of its own, so the name alone is not enough: a file that
            // means *this* one has to import the contract that declares it. The files that use the
            // name without that import are pinned by the test below, so the pair fails closed.
            // The files that use the name without the import are judged here too, by call shape:
            // the use-case-property files may call only bare, the SAF writers only call SAF's
            // `deleteDocument` on their own receivers (see [reachesTheRepositoryMember]).
            .filter { model ->
                DOCUMENT_DELETION_IMPORT in model.imports || model.sourceKey in unresolvableDeleteDocumentUsers
            }
            .filter { model -> model.memberUsages.any { usage -> reachesTheRepositoryMember(model.sourceKey, usage) } }
            .map { model -> model.sourceKey }
            .sorted()

        assertTrue(
            buildString {
                appendLine("Deleting a document goes through DeleteDocumentUseCase, which cancels")
                appendLine("its OCR work first (BeamDocs_App_Flow.md). Only these may call the")
                appendLine("repository member directly:")
                documentDeletionOwners.sorted().forEach { appendLine("- $it") }
                violations.forEach { appendLine(it) }
            },
            violations.isEmpty(),
        )
    }

    /**
     * The hole the gate above cannot close, pinned so it stays one file wide.
     *
     * [KotlinSourceAnalyzer] parses without resolving types, so `x.deleteDocument(id)` does not say
     * which `deleteDocument` it means. The gate uses the contract import as its evidence, and a file
     * that reaches a `DocumentDeletion` without naming the type — through another object's
     * property, or a lambda handed in from composition — carries no such evidence.
     *
     * So every non-owner file that uses a deleting member's name *without* that import is listed
     * here by hand. Each one is a SAF or backup member of the same name, or the injected use case
     * invoked through a property called `deleteDocument`. A new file cannot join them silently: it
     * fails this test and someone has to say which member it meant. Every name in
     * [DOCUMENT_DELETION_MEMBERS] counts, not only `deleteDocument`.
     */
    @Test
    fun everyOtherDeleteDocumentUserIsAccountedFor() {
        assertEquals(
            buildString {
                appendLine("A file using a deleting member's name without importing DocumentDeletion")
                appendLine("cannot be classified by parsing alone. Add it here with the reason, or")
                appendLine("route it through DeleteDocumentUseCase.")
            },
            unresolvableDeleteDocumentUsers.sorted(),
            unclassifiableDeletionUsers(analyzedProductionSources()),
        )
    }

    /**
     * The negative case for the accounting above: a repository reached through another object, in
     * a file that never imports `DocumentDeletion`, is caught for every deleting member.
     */
    @Test
    fun aDeletingMemberUsedWithoutTheContractImportIsCaught() {
        DOCUMENT_DELETION_MEMBERS.forEach { member ->
            val model = KotlinSourceAnalyzer.analyze(
                "feature/example/src/main/java/Cleanup.kt",
                """
                class Cleanup(private val holder: Holder) {
                    suspend fun run(id: Long) {
                        holder.repository.$member(id)
                    }
                }
                """.trimIndent()
            )

            assertEquals(member, listOf(model.sourceKey), unclassifiableDeletionUsers(listOf(model)))
        }
    }

    /**
     * The deleting role itself stays with its owners. A file that imports [DOCUMENT_DELETION_IMPORT]
     * can be handed the deleting members even if it calls none today, so only the owners and the
     * Hilt binding may name it.
     */
    @Test
    fun onlyTheOwnersNameTheDeletionRole() {
        val violations = analyzedProductionSources()
            .filter { model -> DOCUMENT_DELETION_IMPORT in model.imports }
            .map { model -> model.sourceKey }
            .filterNot { key -> key in documentDeletionOwners || key == DOCUMENT_DELETION_BINDING }
            .sorted()

        assertEquals("Only DeleteDocumentUseCase may depend on DocumentDeletion", emptyList<String>(), violations)
    }

    private fun unclassifiableDeletionUsers(models: List<KotlinSourceModel>): List<String> =
        models
            .filterNot { model -> model.sourceKey in documentDeletionOwners }
            .filterNot { model -> DOCUMENT_DELETION_IMPORT in model.imports }
            .filter { model -> model.memberUsages.any { it.name in DOCUMENT_DELETION_MEMBERS } }
            .map { model -> model.sourceKey }
            .sorted()

    /**
     * A usage that reaches a member *on something else*: `repo.deleteDocument(id)` and
     * `repo::deleteDocument` both qualify, and both are the shape a violation takes.
     *
     * A bare `deleteDocument(id)` does not. In every current call site that spelling is the
     * injected `DeleteDocumentUseCase` invoked through a property of that name -- the correct
     * path -- so treating it as a violation would fail [useCasePropertyDeleteDocumentUsers].
     * What it costs is `with(repository) { deleteDocument(id) }`, which no file uses and which
     * the accounting test below would surface the moment one did.
     *
     * In the SAF writers ([safDeleteDocumentReceivers]) the only allowance is SAF's own member:
     * `deleteDocument` called on that file's SAF receivers, bare where the file has its own helper.
     * `deleteDocuments` and `deleteExpiredPendingDraft` have no SAF namesake, so any use of them
     * there is a violation, and so is a callable reference anywhere.
     */
    private fun reachesTheRepositoryMember(sourceKey: String, usage: MemberUsage): Boolean {
        if (usage.name !in DOCUMENT_DELETION_MEMBERS) return false
        if (usage.isCallableReference) return true
        val safReceivers = safDeleteDocumentReceivers[sourceKey]
            ?: return usage.receiver != null
        return usage.name != DELETE_DOCUMENT_MEMBER || usage.receiver !in safReceivers
    }

    /**
     * Startup cleanup used to delete expired drafts inside the repository, through the deleter and
     * past [documentDeletionGoesThroughTheSingleUseCase]: no OCR cancel first, and no eligibility
     * check inside the deletion transaction, so a draft saved meanwhile was deleted. The deletion
     * implementation may reach the deleter only from the members that use case calls. Since B3b
     * that implementation is `DocumentDeletionImpl`; the repository no longer holds the deleter.
     */
    @Test
    fun theDeletionImplReachesTheDeleterOnlyFromItsDeletionMembers() {
        val usages = analyzedProductionSources()
            .single { model -> model.sourceKey == DOCUMENT_DELETION_IMPL }
            .memberUsages
            .filter { usage -> usage.receiver == DOCUMENT_DELETER_PROPERTY }

        assertTrue("the gate found no deleter usage, so it checks nothing", usages.isNotEmpty())
        val violations = usages
            .filterNot { usage -> usage.enclosingFunction in DOCUMENT_DELETION_MEMBERS }
            .map { usage -> "$DOCUMENT_DELETION_IMPL:${usage.line} in ${usage.enclosingFunction}" }

        assertTrue(
            buildString {
                appendLine("DocumentDeletionImpl may call $DOCUMENT_DELETER_PROPERTY only from")
                DOCUMENT_DELETION_MEMBERS.sorted().forEach { appendLine("- $it") }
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
            actual = gatedComposeFiles()
                .filter { file -> file.lineCount() > MAX_FILE_LINES }
                .map { file ->
                    SizeGateViolation(
                        gate = SizeGate.ComposeScreenFile,
                        sourceKey = file.sourceKey(),
                        subject = "file",
                        detail = "${file.lineCount()} lines (limit $MAX_FILE_LINES)",
                    )
                },
            heading = "Compose files (screens, routes, and any file mostly made of @Composable functions) " +
                "must stay within $MAX_FILE_LINES lines.",
        )
    }

    /**
     * Informational, never fails: lists gated files and composables at 90% of their limit or more
     * and writes the list to `build/reports/size-gate-near-limit.txt`, which `codex_check.ps1` prints
     * (Gradle hides test stdout).
     */
    @Test
    fun sizeGatesReportNearLimitFilesWithoutFailing() {
        val report = SizeGateNearLimitReport.render(
            files = gatedComposeFiles().map { file -> file.sourceKey() to file.lineCount() },
            composables = gatedComposables(),
            fileLimit = MAX_FILE_LINES,
            composableLimit = MAX_COMPOSABLE_LINES,
            nonUiFiles = nonUiGatedFiles(),
        )
        val target = File(NEAR_LIMIT_REPORT_PATH)
        target.parentFile.mkdirs()
        target.writeText(report)
        println(report)
    }

    @Test
    fun nonUiFilesStayWithinSizeLimitBeyondCeilings() {
        val problems = NonUiFileSizeGate.problems(nonUiGatedFiles(), nonUiSizeBaseline)

        assertTrue(
            buildString {
                appendLine("Non-UI production files must stay within ${NonUiFileSizeGate.LIMIT} lines.")
                appendLine("Baselined files may not grow past their ceiling; an entry at or under the limit is removed:")
                nonUiSizeBaseline.forEach { entry ->
                    appendLine(
                        "- ${entry.sourceKey}, ceiling=${entry.ceiling}, owner=${entry.owner}, " +
                            "reason=${entry.reason}, removalPlan=${entry.removalPlan}",
                    )
                }
                problems.forEach { appendLine(it) }
            },
            problems.isEmpty(),
        )
    }

    @Test
    fun nonUiSizeBaselineEntriesAreDocumented() {
        val undocumented = nonUiSizeBaseline.filter { entry ->
            entry.owner.isBlank() || entry.reason.isBlank() || entry.removalPlan.isBlank() ||
                entry.ceiling <= NonUiFileSizeGate.LIMIT
        }

        assertTrue(
            "Non-UI size baseline entries must name an owner, reason, removal plan and a ceiling over the limit: " +
                "$undocumented",
            undocumented.isEmpty(),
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
                coreToDomainDependencyExceptions.none { it.matches(source, target) } ->
                reasons += "core-must-not-depend-on-domain"
            forbiddenCoreToCoreDependencies.any { it.source == source && it.target == target } ->
                reasons += "core-to-core-edge-is-reversed"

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

    /** One definition of "production source" for every gate, next to the parse that reads it. */
    private fun productionKotlinFiles(): List<File> = ProductionSourceCorpus.files()

    private fun kotlinSourcesIn(module: String): List<File> {
        val sourceRoot = moduleDir(module).resolve("src")
        if (!sourceRoot.isDirectory) return emptyList()
        return sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
    }

    /** The files the Compose file-size gate covers: `ComposeFileGate` decides, from the parsed model. */
    private fun gatedComposeFiles(): List<File> {
        val gatedKeys = analyzedProductionSources()
            .filter(ComposeFileGate::isGated)
            .map(KotlinSourceModel::sourceKey)
            .toSet()
        return productionKotlinFiles().filter { file -> file.sourceKey() in gatedKeys }
    }

    /** The non-UI size gate's files with their line counts; the gate and the near-limit report both read this. */
    private fun nonUiGatedFiles(): List<Pair<String, Int>> {
        val gatedKeys = analyzedProductionSources()
            .filter(NonUiFileSizeGate::isGated)
            .map(KotlinSourceModel::sourceKey)
            .toSet()
        return productionKotlinFiles()
            .filter { file -> file.sourceKey() in gatedKeys }
            .map { file -> file.sourceKey() to file.lineCount() }
    }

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
        val target: String,
        val owner: String,
        val reason: String,
        val removalPlan: String,
    ) {
        val pair: String = "$source -> $target"

        fun matches(source: String, target: String): Boolean = this.source == source && this.target == target

        fun describe(): String =
            "- $pair, owner=$owner, reason=$reason, removalPlan=$removalPlan"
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
         * The PSI parse of the whole repository, shared with every other gate that needs it. It
         * used to be cached here; it moved to [ProductionSourceCorpus] when a second test class
         * needed the same corpus, because parsing it twice is the expensive way to ask one more
         * question of it.
         */
        val analyzedSources: List<KotlinSourceModel> get() = ProductionSourceCorpus.models
        const val DELETE_DOCUMENT_MEMBER = "deleteDocument"

        /** Every `DocumentDeletion` member; only `DeleteDocumentUseCase` calls them. */
        val DOCUMENT_DELETION_MEMBERS = setOf(
            DELETE_DOCUMENT_MEMBER,
            "deleteDocuments",
            "deleteExpiredPendingDraft",
        )

        const val DOCUMENT_DELETION_IMPL =
            "data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentDeletionImpl.kt"

        const val DOCUMENT_DELETER_PROPERTY = "documentDeleter"

        /** The role that declares the deleting members; the gate's evidence that a file means them. */
        const val DOCUMENT_DELETION_IMPORT =
            "com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion"

        /** Binds [DOCUMENT_DELETION_IMPORT] to the implementation; it calls no member. */
        const val DOCUMENT_DELETION_BINDING =
            "app/src/main/java/com/rafaelpaula/beamdocs/core/di/RepositoryModule.kt"

        /**
         * Files that use the name for SAF's own `deleteDocument`, never for
         * [DOCUMENT_DELETION_IMPORT], with the receivers each one calls it on (`null` is a bare
         * call to the file's own private helper). Only `deleteDocument` on exactly these receivers
         * is exempt from [documentDeletionGoesThroughTheSingleUseCase]; see
         * [reachesTheRepositoryMember].
         */
        val safDeleteDocumentReceivers: Map<String, Set<String?>> = mapOf(
            "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupManifestWriter.kt" to
                setOf("DocumentsContract"),
            "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakDestinationWriter.kt" to
                setOf("documentTree"),
            "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/ExternalPdfBackupWriter.kt" to
                setOf(null, "documentTree", "DocumentsContract"),
        )

        val safDeleteDocumentUsers: Set<String> = safDeleteDocumentReceivers.keys

        /**
         * Files whose only legitimate use of the name is bare: the injected `DeleteDocumentUseCase`
         * held as a property named `deleteDocument` and invoked, or (in `DocumentDetailViewModel`)
         * a private function of that name that delegates to the actions class. They may not import
         * `DocumentDeletion` (see [onlyTheOwnersNameTheDeletionRole]), so the gate judges them
         * by shape instead: the bare call is exempt, and a member reached on another object or by
         * callable reference fails [documentDeletionGoesThroughTheSingleUseCase] as in any other
         * file.
         */
        val useCasePropertyDeleteDocumentUsers = setOf(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailDocumentActions.kt",
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailPostScanActions.kt",
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt",
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsDocumentActions.kt",
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/DiscardPendingScanSessionUseCase.kt",
        )

        /**
         * Every non-owner file that uses a deleting member's name without importing the contract.
         * Every other current call site imports the contract and is judged by the import; these
         * are judged by call shape instead, so none of them is exempt in full.
         */
        val unresolvableDeleteDocumentUsers = safDeleteDocumentUsers + useCasePropertyDeleteDocumentUsers

        /**
         * The contract that declares it, the implementation that performs it, and the one use case
         * that owns the OCR-cancel-first rule.
         */
        val documentDeletionOwners = setOf(
            "domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/repository/DocumentDeletion.kt",
            "domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/usecase/DeleteDocumentUseCase.kt",
            DOCUMENT_DELETION_IMPL,
        )

        const val DOCUMENT_LIST_PACKAGE = "com.rafaelpaula.beamdocs.documents.ui.list"
        val documentListRouteEntryPoints = setOf(
            "$DOCUMENT_LIST_PACKAGE.DocumentsRoute",
            "$DOCUMENT_LIST_PACKAGE.DocumentsRouteChrome",
            "$DOCUMENT_LIST_PACKAGE.DocumentsRouteEntry",
            "$DOCUMENT_LIST_PACKAGE.DocumentsRouteNavigation",
            "$DOCUMENT_LIST_PACKAGE.DocumentsTopLevelMode",
            "$DOCUMENT_LIST_PACKAGE.DocumentsViewModel",
        )
        const val MAX_FILE_LINES = 400
        const val NEAR_LIMIT_REPORT_PATH = "build/reports/size-gate-near-limit.txt"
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
            // `documents.fileUri` is a stored column, not a path: slice 4E rewrites it to a ref,
            // and a consumer that reads it then hands `pdf:<uuid>` to the store as if it were a
            // file name. Nothing above the data layer may read it — take `DocumentItem.pdfPath`,
            // which the repository resolved, or a ref. `thumbnailUri` is deliberately not matched:
            // on a display model it already carries the resolved readable path.
            ForbiddenSourcePattern(
                id = "artifact-column-read",
                regex = Regex("""\.fileUri\b"""),
                reason = "feature source reads the stored artifact column instead of a resolved path",
            ),
        )
        // Empty by design: no feature source touches a platform file type any more. The last
        // entry, ResolvedThumbnail, lost its main-thread `File.isFile` check once the image loader
        // took over reporting whether the readable copy is there. A new entry needs Rafael's
        // approval — the baseline is a shrinking debt list, not a queue.
        val featurePlatformBoundaryBaseline = emptyList<FeaturePlatformBoundaryBaseline>()
        // Empty by design: every screen and composable in the repository now fits the
        // size gates. A new entry needs Rafael's approval — the baseline is a shrinking
        // debt list, not a queue for oversized new code.
        val sizeGateBaseline = emptyList<SizeGateBaseline>()
        // The 500-line non-UI gate (S2) starts from these four files. The ceiling is the size
        // measured on 2026-11-21: the gate fails above it, and asks to remove the entry at 500 or
        // less. A new entry needs Rafael's approval; the list only shrinks.
        val nonUiSizeBaseline = listOf(
            NonUiSizeEntry(
                sourceKey = "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfPageRepository.kt",
                ceiling = 686,
                owner = "Viewer rendering",
                reason = "facade, session delegate, render worker and timing logs share one file",
                removalPlan = "move the render worker and timing logs out of the delegate at the next viewer-render change",
            ),
            NonUiSizeEntry(
                sourceKey = "data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt",
                ceiling = 674,
                owner = "Backup archive format",
                reason = "format limits, archive codec and encrypted creator live together so writer and reader cannot drift",
                removalPlan = "split codec and encrypted creator into files behind the shared format limits",
            ),
            NonUiSizeEntry(
                sourceKey = "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/ShareManager.kt",
                ceiling = 585,
                owner = "Export and share",
                reason = "share, bulk share, view and print intents plus prepared-share validation in one manager",
                removalPlan = "extract prepared-share validation and the allowed-root checks at the next share slice",
            ),
            NonUiSizeEntry(
                sourceKey = "core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFirstPagePreviewCache.kt",
                ceiling = 549,
                owner = "Preview cache",
                reason = "gateway, memory cache, disk cache and logging share one delegate",
                removalPlan = "extract the disk store from the render path at the next preview-cache change",
            ),
        )
        val architectureExceptions = listOf(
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
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/DocumentReminderWorker.kt",
                patternId = "data-package-outside-data-module",
                owner = "Stage 3 P3 Boundary hygiene",
                reason = "WorkManager stores this fully qualified class name in every work item it enqueues and HiltWorkerFactory resolves the worker by that name, so moving the class would break work already scheduled under the old name",
                removalPlan = "rename or move only in a slice that still handles work stored under the old name, for example a delegating class kept at this name; WorkerClassNameContractTest pins the name",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/DocumentThumbnailRepairWorker.kt",
                patternId = "data-package-outside-data-module",
                owner = "Startup performance repair slice",
                reason = "WorkManager stores this fully qualified class name in every work item it enqueues and HiltWorkerFactory resolves the worker by that name, so moving the class would break work already scheduled under the old name",
                removalPlan = "rename or move only in a slice that still handles work stored under the old name, for example a delegating class kept at this name; WorkerClassNameContractTest pins the name",
            ),
            ArchitectureException(
                gate = Gate.PackageConvention,
                sourceKey = "app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/PendingScanSessionFinalizeWorker.kt",
                patternId = "data-package-outside-data-module",
                owner = "PendingScanSession finalization bridge",
                reason = "WorkManager stores this fully qualified class name in every work item it enqueues and HiltWorkerFactory resolves the worker by that name, so moving the class would break work already scheduled under the old name",
                removalPlan = "rename or move only in a slice that still handles work stored under the old name, for example a delegating class kept at this name; WorkerClassNameContractTest pins the name",
            ),
        )
        val knownSplitPackages = listOf(
            KnownSplitPackage(
                packageName = "com.rafaelpaula.beamdocs.documents.domain.intelligence",
                modules = listOf(":app", ":domain:documents"),
                owner = "Smart Recognition runtime boundary",
                reason = "the Android model adapter mirrors the domain intelligence package for DI/runtime compatibility",
                removalPlan = "move Android model runtime adapters to a data/platform package if the model graduates beyond shadow usage",
            ),
        )
        val reservedEmptyModules = emptyList<ReservedEmptyModule>()
        const val BACKUP_SIGNATURE_CONTRACTS_REASON =
            "the contracts BackupRepository, BackupFolderGrant, SavedSignatureRepository and SignatureSource take " +
                "OperationalUri from the Android library :core:privacy (it wraps android.net.Uri), while " +
                ":domain:backup and :domain:signatures are JVM libraries that cannot depend on it"
        const val BACKUP_SIGNATURE_CONTRACTS_REMOVAL_PLAN = "none planned; needs its own architecture decision"

        /** Core-to-core edges that must point the other way (SEC2i-b). */
        val forbiddenCoreToCoreDependencies = listOf(
            ModuleDependency(source = ":core:storage", target = ":core:scanner"),
        )

        val coreToDomainDependencyExceptions = listOf(
            CoreToDomainDependencyException(
                source = ":core:platform",
                target = ":domain:backup",
                owner = "Platform contract boundary",
                reason = BACKUP_SIGNATURE_CONTRACTS_REASON,
                removalPlan = BACKUP_SIGNATURE_CONTRACTS_REMOVAL_PLAN,
            ),
            CoreToDomainDependencyException(
                source = ":core:platform",
                target = ":domain:signatures",
                owner = "Platform contract boundary",
                reason = BACKUP_SIGNATURE_CONTRACTS_REASON,
                removalPlan = BACKUP_SIGNATURE_CONTRACTS_REMOVAL_PLAN,
            ),
        )
    }
}
