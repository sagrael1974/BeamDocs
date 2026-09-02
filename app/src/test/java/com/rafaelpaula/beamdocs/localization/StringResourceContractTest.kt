package com.rafaelpaula.beamdocs.localization

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Half A of the string-resource gate: every module that ships resources must
 * translate its whole default key set into every locale it declares, and must
 * not carry a translation whose default key is gone.
 *
 * Names only. The value regex used by `BackupSettingsCopyContractTest` cannot be
 * reused here: it stops at the first `<`, so it drops multi-line values and any
 * value containing `<xliff:g>`. This gate never looks at a value.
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
 * Half B (no cross-module duplicate keys) arrives with S2.8, once `:app` has
 * stopped shadowing `:core:ui`.
 */
class StringResourceContractTest {

    @Test
    fun everyLocaleTranslatesTheWholeDefaultKeySetBeyondBaseline() {
        val actual = resourceModules().flatMap { module -> module.gapLines() }.toSortedSet()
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
        val orphans = resourceModules().flatMap { module -> module.orphanLines() }.sorted()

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
        val modules = resourceModules()

        assertTrue(
            "The gate found no resource modules; the repository walk is broken, not the resources.",
            modules.size >= 3,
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

    private data class ResourceKey(val resourceType: String, val name: String)

    private class ResourceModule(
        val name: String,
        val defaultKeys: Set<ResourceKey>,
        val localized: Map<String, Set<ResourceKey>>,
    ) {
        fun gapLines(): List<String> = localized.flatMap { (locale, keys) ->
            (defaultKeys - keys).map { key -> line(locale, key) }
        }

        fun orphanLines(): List<String> = localized.flatMap { (locale, keys) ->
            (keys - defaultKeys).map { key -> line(locale, key) }
        }

        private fun line(locale: String, key: ResourceKey): String =
            "$name | $locale | ${key.resourceType} | ${key.name}"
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

    private fun resourceModules(): List<ResourceModule> =
        repositoryRoot.walkTopDown()
            .onEnter { directory -> directory.name !in SkippedDirectories }
            .filter { directory ->
                directory.isDirectory &&
                    directory.name == "res" &&
                    directory.invariantPath.contains("/src/main/")
            }
            .mapNotNull { resourceDirectory ->
                val defaults = resourceDirectory.resolve("values").resolve("strings.xml")
                if (!defaults.isFile) return@mapNotNull null
                val localized = resourceDirectory.listFiles()
                    .orEmpty()
                    .filter { directory -> directory.isDirectory && directory.name.startsWith("values-") }
                    .mapNotNull { directory ->
                        val file = directory.resolve("strings.xml")
                        if (file.isFile) directory.name to resourceKeysIn(file) else null
                    }
                    .toMap()
                ResourceModule(
                    name = moduleNameOf(resourceDirectory),
                    defaultKeys = resourceKeysIn(defaults),
                    localized = localized,
                )
            }
            .sortedBy(ResourceModule::name)
            .toList()

    private fun moduleNameOf(resourceDirectory: File): String =
        resourceDirectory.invariantPath
            .removePrefix(repositoryRoot.invariantPath)
            .trim('/')
            .substringBefore("/src/main/")
            .replace('/', ':')

    private fun resourceKeysIn(file: File): Set<ResourceKey> =
        ResourceTagRegex.findAll(file.readText())
            .mapNotNull { match ->
                val tag = match.value
                if (NotTranslatableRegex.containsMatchIn(tag)) return@mapNotNull null
                val name = NameRegex.find(tag)?.groupValues?.get(1) ?: return@mapNotNull null
                ResourceKey(resourceType = match.groupValues[1], name = name)
            }
            .toSet()

    private val File.invariantPath: String
        get() = path.replace(File.separatorChar, '/')

    companion object {
        private val SkippedDirectories = setOf("build", ".git", ".gradle", ".idea", "worktrees")

        private val ResourceTagRegex = Regex("""<(string|plurals)\b[^>]*>""")
        private val NameRegex = Regex("""\bname="([^"]+)"""")
        private val NotTranslatableRegex = Regex("""\btranslatable\s*=\s*"false"""")

        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }

        /**
         * Missing translations that predate this gate. Grouped by key; each entry
         * expands to one line per locale, matched exactly against the resources.
         *
         * S2.9 backfills these. Until then the gate stops the set from growing.
         */
        private val localizationBaseline = listOf(
        LocalizationGap(
            module = "core:ui",
            resourceType = "plurals",
            key = "cd_page_count",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "content-descriptions",
            reason =
                "Accessibility content descriptions landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "plurals",
            key = "folders_active_filters_status",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "folders",
            reason =
                "Folder hub copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "plurals",
            key = "ocr_word_count",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "ocr-panel",
            reason =
                "OCR panel and text-actions copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "cd_create_folder",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "content-descriptions",
            reason =
                "Accessibility content descriptions landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_created_at",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_file_size",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_file_type",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_file_type_pdf",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_meta_no_text",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_meta_ocr_failed",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_meta_ocr_running",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_meta_text_detected",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_ocr_show_recognized_text",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "detail_title",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-detail",
            reason =
                "Document detail metadata copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "document_added_date",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-list",
            reason =
                "Document list copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "document_text_panel_copy",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-list",
            reason =
                "Document list copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "empty_unassigned_documents",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "document-list",
            reason =
                "Document list empty-state copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "folder_empty_root_meta",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "folders",
            reason =
                "Folder hub copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "folders_organize_screen_title",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "folders",
            reason =
                "Folder hub copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "ocr_panel_close",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "ocr-panel",
            reason =
                "OCR panel and text-actions copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "ocr_panel_collapse",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "ocr-panel",
            reason =
                "OCR panel and text-actions copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "ocr_panel_expand",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "ocr-panel",
            reason =
                "OCR panel and text-actions copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "ocr_text_info",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "ocr-panel",
            reason =
                "OCR panel and text-actions copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "ocr_text_more_actions",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "ocr-panel",
            reason =
                "OCR panel and text-actions copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "ocr_text_share_text",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "ocr-panel",
            reason =
                "OCR panel and text-actions copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "pdf_preview_error_corrupted",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "pdf-preview",
            reason =
                "PDF preview error copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "pdf_preview_error_missing",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "pdf-preview",
            reason =
                "PDF preview error copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "pdf_preview_error_open_failed",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "pdf-preview",
            reason =
                "PDF preview error copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_detected_type_value",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Dead key kept only by a PostScanSmartPrefillTest assertion; scheduled for deletion.",
            removalPlan = "S2.7 deletes the key; it has no production reader.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_no_folder_option_body",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_postscan_banner_body",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_postscan_sheet_body",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_reject_suggestion",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_action_move",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_action_rename",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_action_review",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_action_use_name",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_open_review",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_suggested_folder",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_suggested_name",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_suggestion_to_review",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "smart_row_suggestions_found",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "smart-organization",
            reason =
                "Smart Organization row and post-scan copy landed after the last translation pass.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_body",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_cd_available_free",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_cd_available_pro",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_cd_limited_free",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_chip_encrypted_storage",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_chip_local_device",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_chip_no_account",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_cta_first_run",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_cta_settings",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_app_lock",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_backup_restore",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_cleanup",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_encrypted_storage",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_folders_search",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_import_pdf",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_local_ocr",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_local_processing",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_saved_documents",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_scan_pdf",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_share_print",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_sign",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_feature_smart",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_limit_free",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_limit_pro",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_plan_free_short",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_plan_pro_short",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_privacy_body",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_privacy_title",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_section_limit",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_section_organization",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_section_privacy",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_section_scan_pdf",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_settings_title",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_status_free_body",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_status_free_title",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_status_pro_body",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_status_pro_title",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        LocalizationGap(
            module = "core:ui",
            resourceType = "string",
            key = "welcome_value_title",
            locales = setOf("values-es", "values-fr", "values-it", "values-nl", "values-pt"),
            owner = "welcome-value-screen",
            reason =
                "Value screen shipped English-only outside en/de/pl; the copy is still under product review.",
            removalPlan = "S2.9 backfills the missing es/fr/it/nl/pt translations.",
        ),
        )
    }
}
