package com.rafaelpaula.beamdocs.settings.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BackupSettingsCopyContractTest {
    @Test
    fun backupScreenAndLocalizedResources_doNotExposeTechnicalArchiveJargon() {
        val source = File("src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsScreen.kt")
        val resourceRoot = File("../../core/ui/src/main/res")
        require(source.isFile) { "BackupSettingsScreen.kt must be resolved module-relatively" }
        require(resourceRoot.isDirectory) { "core:ui resources must be resolved explicitly" }

        val userFacingText = resourceRoot.walkTopDown()
            .filter { it.isFile && it.name == "strings.xml" }
            .flatMap { file -> namedTexts(file.readText()) }
            .filter { (name, _) -> BACKUP_KEY_PREFIXES.any(name::startsWith) }
            .map { (_, text) -> text }
            .joinToString("\n")
        listOf("manifest", "aad", "payload", "encrypted payload", "prepare failure")
            .forEach { forbidden ->
                assertFalse(
                    "backup settings copy must not expose '$forbidden'",
                    userFacingText.contains(forbidden, ignoreCase = true)
                )
            }
    }

    @Test
    fun pdfCopyLabels_doNotMarketTheAdvancedSectionAsABackup() {
        val resourceRoot = File("../../core/ui/src/main/res")
        val keys = setOf(
            "backup_advanced_section",
            "backup_pdf_copies_title",
            "backup_pdf_auto_title",
            "backup_pdf_last_title",
            "backup_pdf_copy_now_action",
            "backup_pdf_restore_action"
        )
        val localeDirectories = listOf("values", "values-de", "values-es", "values-fr", "values-it", "values-nl", "values-pl", "values-pt")
            .map { resourceRoot.resolve(it) }
        localeDirectories.forEach { directory ->
            val values = STRING_PATTERN.findAll(directory.resolve("strings.xml").readText())
                .mapNotNull { match ->
                    match.groupValues[1]
                        .takeIf(keys::contains)
                        ?.let { key -> key to match.groupValues[2] }
                }
                .toMap()
            assertEquals(keys, values.keys)
            values.forEach { (key, value) ->
                assertFalse("$key must not use backup as its primary label: $value", value.contains("backup", true))
            }
            // The advanced rank is carried by its own section label, so no localized title may
            // reintroduce it as a prefix.
            val advancedLabel = values.getValue("backup_advanced_section")
            assertFalse(
                "backup_pdf_copies_title must not prefix the advanced label: ${values.getValue("backup_pdf_copies_title")}",
                values.getValue("backup_pdf_copies_title").startsWith(advancedLabel, ignoreCase = true)
            )
        }
    }

    @Test
    fun countPlurals_showTheCountInEveryQuantityOfEveryLocale() {
        val resourceRoot = File("../../core/ui/src/main/res")
        LOCALE_DIRECTORIES.forEach { directory ->
            val plurals = PLURALS_PATTERN.findAll(resourceRoot.resolve(directory).resolve("strings.xml").readText())
                .associate { match -> match.groupValues[1] to match.groupValues[2] }
            COUNT_PLURALS.forEach { (key, countPlaceholder) ->
                val body = plurals[key] ?: throw AssertionError("$directory must declare <plurals name=\"$key\">")
                val items = ITEM_PATTERN.findAll(body).map { it.groupValues[1] to it.groupValues[2] }.toList()
                assertTrue("$directory $key has no items", items.isNotEmpty())
                // French and Portuguese use "one" for 0 as well, so no quantity may drop the number.
                items.forEach { (quantity, text) ->
                    assertTrue("$directory $key $quantity must show $countPlaceholder: $text", text.contains(countPlaceholder))
                }
            }
        }
    }

    private companion object {
        val BACKUP_KEY_PREFIXES = listOf("backup_", "encrypted_backup_", "encrypted_restore_", "restore_auto_")
        val STRING_PATTERN = Regex("""<string\s+name="([^"]+)">([^<]*)</string>""")
        val PLURALS_PATTERN = Regex("""<plurals\s+name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
        val ITEM_PATTERN = Regex("""<item\s+quantity="([^"]+)">([^<]*)</item>""")
        val LOCALE_DIRECTORIES = listOf(
            "values", "values-de", "values-es", "values-fr", "values-it", "values-nl", "values-pl", "values-pt"
        )
        val COUNT_PLURALS = mapOf(
            "backup_last_completed" to "%1\$d",
            "encrypted_backup_last_completed" to "%2\$d",
            "encrypted_backup_last_completed_with_issues" to "%2\$d"
        )

        /** Every `<string>` value and every `<plurals>` item, each paired with its resource name. */
        fun namedTexts(xml: String): Sequence<Pair<String, String>> =
            STRING_PATTERN.findAll(xml).map { it.groupValues[1] to it.groupValues[2] } +
                PLURALS_PATTERN.findAll(xml).flatMap { plural ->
                    ITEM_PATTERN.findAll(plural.groupValues[2]).map { plural.groupValues[1] to it.groupValues[2] }
                }
    }
}
