package com.rafaelpaula.beamdocs.core.navigation

import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class NavigationContractBoundaryTest {
    @Test
    fun documentListFilterAcceptsOnlyAllowlistedRouteKeys() {
        assertEquals(DocumentListFilter.ALL, DocumentListFilter.fromRouteKey("all"))
        assertEquals(DocumentListFilter.RECENT, DocumentListFilter.fromRouteKey("recent"))
        assertEquals(DocumentListFilter.UNASSIGNED, DocumentListFilter.fromRouteKey("unassigned"))

        assertNull(DocumentListFilter.fromRouteKey(null))
        assertNull(DocumentListFilter.fromRouteKey(""))
        assertNull(DocumentListFilter.fromRouteKey("favorites"))
        assertNull(DocumentListFilter.fromRouteKey("../recent"))
    }

    @Test
    fun documentListOriginAcceptsOnlyAllowlistedRouteKeys() {
        assertEquals(DocumentListOrigin.Start, DocumentListOrigin.fromRouteKey("start"))
        assertEquals(DocumentListOrigin.Folders, DocumentListOrigin.fromRouteKey("folders"))
        assertEquals(DocumentListOrigin.DueDates, DocumentListOrigin.fromRouteKey("dueDates"))

        assertNull(DocumentListOrigin.fromRouteKey(null))
        assertNull(DocumentListOrigin.fromRouteKey(""))
        assertNull(DocumentListOrigin.fromRouteKey("settings"))
        assertNull(DocumentListOrigin.fromRouteKey("favorites"))
        assertNull(DocumentListOrigin.fromRouteKey("../folders"))
    }

    @Test
    fun documentListRouteCarriesOptionalOrigin() {
        assertEquals(
            "documents/list/recent?origin=start",
            Routes.documentList(DocumentListFilter.RECENT)
        )
        assertEquals(
            "documents/list/unassigned?origin=folders",
            Routes.documentList(DocumentListFilter.UNASSIGNED, DocumentListOrigin.Folders)
        )
    }

    @Test
    fun navigationContractDoesNotImportAppFeatureOrDataImplementationPackages() {
        val violations = File("src/main/kotlin")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines()
                    .map { it.trim() }
                    .filter { it.startsWith("import ") }
                    .map { importLine ->
                        file.relativeTo(File("src/main/kotlin")).invariantSeparatorsPath to
                            importLine.removePrefix("import ").substringBefore(" as ").trim()
                    }
                    .filter { (_, importName) ->
                        forbiddenImportPrefixes.any { importName.startsWith(it) }
                    }
            }
            .map { (path, importName) -> "$path imports $importName" }
            .toList()

        assertTrue(
            "core:navigation-contract must stay free of app, feature and data implementation imports:\n" +
                violations.joinToString(separator = "\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun navigationContractDoesNotDependOnAppFeatureOrDataModules() {
        val forbiddenProjectDependencies = listOf(
            "project(\":app\")",
            "project(\":data:",
            "project(\":feature:",
        )
        val violations = File("build.gradle.kts")
            .readLines()
            .mapIndexedNotNull { index, line ->
                forbiddenProjectDependencies
                    .firstOrNull { forbidden -> line.contains(forbidden) }
                    ?.let { "build.gradle.kts:${index + 1} contains $it" }
            }

        assertTrue(
            "core:navigation-contract must not depend on app, data or feature modules:\n" +
                violations.joinToString(separator = "\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun featureModulesDoNotDependOnOtherFeatureModules() {
        val featureRoot = File("../..", "feature")
        val violations = if (featureRoot.exists()) {
            featureRoot
                .walkTopDown()
                .filter { it.isFile && it.name == "build.gradle.kts" }
                .flatMap { buildFile ->
                    buildFile.readLines()
                        .mapIndexedNotNull { index, line ->
                            val dependency = featureDependencyRegex.find(line)?.value
                            dependency?.let {
                                "${buildFile.relativeTo(featureRoot).invariantSeparatorsPath}:${index + 1} contains $it"
                            }
                        }
                }
                .toList()
        } else {
            emptyList()
        }

        assertTrue(
            "feature modules must not depend directly on other feature modules:\n" +
                violations.joinToString(separator = "\n"),
            violations.isEmpty(),
        )
    }

    private companion object {
        val forbiddenImportPrefixes = listOf(
            "com.rafaelpaula.beamdocs.MainActivity",
            "com.rafaelpaula.beamdocs.ScannerApp",
            "com.rafaelpaula.beamdocs.backup.data.",
            "com.rafaelpaula.beamdocs.core.di.",
            "com.rafaelpaula.beamdocs.documents.data.",
            "com.rafaelpaula.beamdocs.documents.ui.",
            "com.rafaelpaula.beamdocs.paywall.",
            "com.rafaelpaula.beamdocs.scanner.",
            "com.rafaelpaula.beamdocs.settings.",
            "com.rafaelpaula.beamdocs.signatures.",
        )
        val featureDependencyRegex = Regex("""project\(":feature:[^"]+"\)""")
    }
}
