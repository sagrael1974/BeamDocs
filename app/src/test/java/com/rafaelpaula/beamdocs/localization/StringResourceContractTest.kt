package com.rafaelpaula.beamdocs.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Half A of the string-resource gate: every module that ships resources must
 * translate its whole default key set into every locale it declares, and must
 * not carry a translation whose default key is gone.
 *
 * `translatable="false"` entries are excluded on both sides — a key marked
 * untranslatable is not a gap in `values-es`.
 *
 * The baseline is keyed, not numeric, and matched exactly in both directions
 * like `sizeGateBaseline`: a new gap fails, and a gap that has been closed must
 * be deleted from the baseline. A count would let one defect be swapped for
 * another. Entries are grouped by key with a locale set — the shape
 * `FeaturePlatformBoundaryBaseline` uses for its pattern ids — so the owner,
 * reason and removal plan are stated once per key rather than five times.
 *
 * Half B lives in `CrossModuleStringOwnershipTest`; both read the same walk
 * from `ResourceInventory`.
 */
class StringResourceContractTest {

    @Test
    fun everyLocaleTranslatesTheWholeDefaultKeySetBeyondBaseline() {
        val actual = ResourceInventory.modules().flatMap { module -> module.gapLines() }.toSortedSet()
        val expected = localizationBaseline.flatMapTo(sortedSetOf(), LocalizationGap::baselineLines)
        val added = actual - expected
        val removed = expected - actual

        assertTrue(
            buildString {
                appendLine(
                    "Every `values-<locale>/strings.xml` must define the same keys as `values/strings.xml`."
                )
                appendLine(
                    "Missing translations are a shrinking baseline and must name an owner, reason and removal plan."
                )
                if (added.isNotEmpty()) {
                    appendLine("New gaps:")
                    added.forEach { line -> appendLine("  $line") }
                }
                if (removed.isNotEmpty()) {
                    appendLine("Closed baseline entries to remove:")
                    removed.forEach { line -> appendLine("  $line") }
                }
            },
            added.isEmpty() && removed.isEmpty(),
        )
    }

    @Test
    fun noLocaleKeepsATranslationWhoseDefaultKeyIsGone() {
        val orphans = ResourceInventory.modules().flatMap { module -> module.orphanLines() }.sorted()

        assertTrue(
            buildString {
                appendLine(
                    "A `values-<locale>/strings.xml` entry whose key no longer exists in `values/strings.xml` " +
                        "is dead weight: it can never be resolved."
                )
                appendLine("Delete these entries, or restore the default key they translate:")
                orphans.forEach { line -> appendLine("  $line") }
            },
            orphans.isEmpty(),
        )
    }

    @Test
    fun localizationBaselineEntriesAreDocumented() {
        val undocumented = localizationBaseline.filter { entry ->
            entry.owner.isBlank() || entry.reason.isBlank() || entry.removalPlan.isBlank()
        }

        assertTrue(
            "Localization baseline entries must name an owner, reason and removal plan: " +
                undocumented.map(LocalizationGap::describe),
            undocumented.isEmpty(),
        )
    }

    @Test
    fun theGateActuallyReadsResources() {
        val modules = ResourceInventory.modules()

        // Named, not counted: a module may legitimately drop its last string (:data:signatures did).
        assertTrue(
            "The gate did not find the app and core:ui resources; the repository walk is broken, not the resources.",
            modules.map { module -> module.name }.containsAll(listOf("app", "core:ui")),
        )
        modules.forEach { module ->
            assertTrue(
                "Module ${module.name} must declare default string resources.",
                module.defaultKeys.isNotEmpty(),
            )
            assertTrue(
                "Module ${module.name} must declare localized string resources.",
                module.localized.isNotEmpty(),
            )
        }
    }

    @Test
    fun theGateReportsAGapItIsGiven() {
        val translated = ResourceKey(resourceType = "string", name = "detail_title")
        val untranslated = ResourceKey(resourceType = "plurals", name = "ocr_word_count")

        val module = ResourceModule(
            name = "core:ui",
            defaultKeys = setOf(translated, untranslated),
            declaredKeys = setOf(translated, untranslated),
            localized = mapOf("values-es" to setOf(translated)),
        )

        assertEquals(listOf("core:ui | values-es | plurals | ocr_word_count"), module.gapLines())
        assertEquals(emptyList<String>(), module.orphanLines())
    }

    @Test
    fun theGateReportsAnOrphanItIsGiven() {
        val kept = ResourceKey(resourceType = "string", name = "detail_title")
        val dropped = ResourceKey(resourceType = "string", name = "smart_detected_type_value")

        val module = ResourceModule(
            name = "core:ui",
            defaultKeys = setOf(kept),
            declaredKeys = setOf(kept),
            localized = mapOf("values-pl" to setOf(kept, dropped)),
        )

        assertEquals(
            listOf("core:ui | values-pl | string | smart_detected_type_value"),
            module.orphanLines(),
        )
        assertEquals(emptyList<String>(), module.gapLines())
    }

    private data class LocalizationGap(
        val module: String,
        val resourceType: String,
        val key: String,
        val locales: Set<String>,
        val owner: String,
        val reason: String,
        val removalPlan: String,
    ) {
        val baselineLines: Set<String> =
            locales.mapTo(sortedSetOf()) { locale -> "$module | $locale | $resourceType | $key" }

        fun describe(): String =
            "- $module $resourceType $key ${locales.sorted()}, owner=$owner, " +
                "reason=$reason, removalPlan=$removalPlan"
    }

    companion object {

        /**
         * Missing translations, grouped by key; each entry expands to one line
         * per locale and is matched exactly against the resources.
         *
         * S2.9 closed every entry, so the list is empty and the gate now demands
         * a complete translation of every module's default key set. A new gap has
         * to be argued for here before it can land.
         */
        private val localizationBaseline = emptyList<LocalizationGap>()
    }
}
