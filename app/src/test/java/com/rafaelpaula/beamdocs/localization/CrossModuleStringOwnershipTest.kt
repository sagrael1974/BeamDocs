package com.rafaelpaula.beamdocs.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Half B of the string-resource gate: one key, one owning module.
 *
 * Android merges library resources into the application, and on a name clash
 * `:app` silently wins. That is not a build error and no compiler sees it, so a
 * `:core:ui` string can be shadowed by a stale `:app` copy for months — the
 * exact defect S2.6 removed by deleting 416 duplicated keys.
 *
 * A same-named key is not a defect by itself; unjustified shared copy and wrong
 * ownership are. So the inventory below is an allowlist, not a count: an entry
 * names the owning module and why the duplicate is legitimate. It is matched
 * exactly in both directions like `localizationBaseline` — a new duplicate
 * fails, and an entry whose duplicate is gone must be deleted.
 *
 * It is currently empty. Every module owns a disjoint key set, so the gate runs
 * without a baseline.
 *
 * Untranslatable keys count here even though half A skips them:
 * `translatable="false"` says a key is not for translators, not that another
 * module may shadow it.
 */
class CrossModuleStringOwnershipTest {

    @Test
    fun noResourceKeyIsDeclaredByTwoModulesBeyondInventory() {
        val actual = duplicateLines(ResourceInventory.modules()).toSortedSet()
        val expected = crossModuleDuplicates.mapTo(sortedSetOf(), SharedResourceKey::inventoryLine)
        val added = actual - expected
        val removed = expected - actual

        assertTrue(
            buildString {
                appendLine("A resource key must be declared by exactly one module.")
                appendLine(
                    "On a clash the application module silently shadows the library, and nothing in the " +
                        "build reports it."
                )
                appendLine(
                    "Move the key to its owning module and repoint the callers, or record it below with an " +
                        "owner and a reason."
                )
                if (added.isNotEmpty()) {
                    appendLine("New cross-module duplicates:")
                    added.forEach { line -> appendLine("  $line") }
                }
                if (removed.isNotEmpty()) {
                    appendLine("Resolved inventory entries to remove:")
                    removed.forEach { line -> appendLine("  $line") }
                }
            },
            added.isEmpty() && removed.isEmpty(),
        )
    }

    @Test
    fun inventoryEntriesAreDocumented() {
        val undocumented = crossModuleDuplicates.filter { entry ->
            entry.owner.isBlank() || entry.reason.isBlank() || entry.modules.size < 2
        }

        assertTrue(
            "Every shared-key entry must name an owning module, a reason and at least two modules: " +
                undocumented.map(SharedResourceKey::describe),
            undocumented.isEmpty(),
        )
    }

    @Test
    fun theGateReportsADuplicateItIsGiven() {
        val shared = ResourceKey(resourceType = "string", name = "settings_title")
        val ownOnly = ResourceKey(resourceType = "string", name = "app_name")

        val lines = duplicateLines(
            listOf(
                module("app", setOf(shared, ownOnly)),
                module("core:ui", setOf(shared)),
                module("data:signatures", setOf(ResourceKey("string", "signed_copy_file_name"))),
            )
        )

        assertEquals(listOf("string | settings_title | app, core:ui"), lines)
    }

    @Test
    fun theGateActuallyReadsSeveralResourceModules() {
        val modules = ResourceInventory.modules()

        assertTrue(
            "The gate found fewer than two resource modules; with one module it can never see a duplicate.",
            modules.size >= 2,
        )
        assertTrue(
            "Every resource module must declare default keys, or the walk is reading the wrong directories.",
            modules.all { module -> module.declaredKeys.isNotEmpty() },
        )
    }

    private fun module(name: String, keys: Set<ResourceKey>): ResourceModule =
        ResourceModule(
            name = name,
            defaultKeys = keys,
            declaredKeys = keys,
            localized = emptyMap(),
        )

    private data class SharedResourceKey(
        val resourceType: String,
        val key: String,
        val modules: Set<String>,
        val owner: String,
        val reason: String,
    ) {
        val inventoryLine: String = "$resourceType | $key | ${modules.sorted().joinToString(", ")}"

        fun describe(): String = "- $resourceType $key ${modules.sorted()}, owner=$owner, reason=$reason"
    }

    private companion object {

        /**
         * Cross-module duplicates that are deliberate. Empty since S2.6 deleted
         * the `:app` copies of the `:core:ui` canon; a new entry needs Rafael's
         * approval, not a passing build.
         */
        private val crossModuleDuplicates = emptyList<SharedResourceKey>()

        private fun duplicateLines(modules: List<ResourceModule>): List<String> =
            modules.flatMap { module -> module.declaredKeys.map { key -> key to module.name } }
                .groupBy({ (key, _) -> key }, { (_, moduleName) -> moduleName })
                .filterValues { owners -> owners.size > 1 }
                .map { (key, owners) ->
                    "${key.resourceType} | ${key.name} | ${owners.sorted().joinToString(", ")}"
                }
                .sorted()
    }
}
