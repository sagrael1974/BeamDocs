package com.rafaelpaula.beamdocs.settings.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Copy rules for the root Settings list: every row subtitle is either a current value or a short
 * feature description, and none of them is a sentence with a full stop.
 */
class SettingsCopyContractTest {
    @Test
    fun statefulSubtitleKeys_existInEveryActiveLocale() {
        (STATE_KEYS + STRUCTURE_KEYS).forEach { key ->
            localeDirectories().forEach { directory ->
                assertNotNull(
                    "$key is missing from ${directory.name}",
                    stringsOf(directory)[key]
                )
            }
        }
    }

    @Test
    fun rootSettingsSubtitles_haveNoTrailingPeriod() {
        localeDirectories().forEach { directory ->
            val values = stringsOf(directory)
            SUBTITLE_KEYS.forEach { key ->
                val value = values[key] ?: error("$key is missing from ${directory.name}")
                assertFalse(
                    "$key must not end with a period in ${directory.name}: $value",
                    value.trimEnd().endsWith(".")
                )
            }
        }
    }

    /**
     * The root list is assembled from its section files, so the contract is stated over the whole
     * Settings tree rather than over the one file that used to hold every row.
     */
    @Test
    fun rootSettings_usesTheCompactInformationArchitecture() {
        val settingsUiSource = settingsSources().joinToString(System.lineSeparator()) { it.readText() }

        assertTrue(settingsUiSource.contains("R.string.settings_data_backup"))
        assertTrue(settingsUiSource.contains("R.string.version"))
        assertTrue(settingsUiSource.contains("R.string.settings_privacy_protection"))
        assertTrue(settingsUiSource.contains("R.string.screenshots_allowed_title"))
        assertFalse(settingsUiSource.contains("qa_screenshots"))
        assertFalse(settingsUiSource.contains("R.string.settings_data_section"))
        assertFalse(settingsUiSource.contains("R.string.settings_free_pro_info_"))
        assertFalse(settingsUiSource.contains("R.string.app_lock_state_"))
    }

    @Test
    fun switchRows_doNotAlsoExposeTheParentRowClickAction() {
        val sharedComponentsSource = settingsSources()
            .first { it.name == "SettingsSharedComponents.kt" }
            .readText()

        assertTrue(sharedComponentsSource.contains("onClick != null && !trailing.atEnd"))
    }

    /** The subtitle used to restate its own title; it now says what the screen actually offers. */
    @Test
    fun dataBackupSubtitle_describesTheContentInsteadOfRepeatingTheTitle() {
        localeDirectories().forEach { directory ->
            val values = stringsOf(directory)
            val title = values.getValue("settings_data_backup")
            val subtitle = values.getValue("settings_data_backup_desc")
            assertNotEquals("settings_data_backup_desc restates its title in ${directory.name}", title, subtitle)
            assertTrue(
                "settings_data_backup_desc must name the PDF copies in ${directory.name}: $subtitle",
                subtitle.contains("pdf", ignoreCase = true)
            )
        }
    }

    @Test
    fun appResourceOverride_matchesTheSettingsBackupCopy() {
        localeDirectories().zip(appLocaleDirectories()).forEach { (coreDirectory, appDirectory) ->
            val coreValue = stringsOf(coreDirectory).getValue("settings_data_backup_desc")
            val appValue = stringsOf(appDirectory)["settings_data_backup_desc"]
            assertTrue(
                "app Settings copy must not override ${coreDirectory.name} with stale text",
                appValue == null || appValue == coreValue
            )
        }
    }

    /**
     * The About row renders BuildConfig values, so no Settings source may carry a version literal
     * or hand-build the build line; both used to drift silently from the real release.
     */
    @Test
    fun settingsSources_containNoHardcodedVersionOrBuildLiteral() {
        settingsSources().forEach { source ->
            val text = source.readText()
            assertFalse("${source.name} hardcodes a version name", text.contains("1.0.0"))
            assertFalse("${source.name} hardcodes a build label", text.contains("\"build ", ignoreCase = true))
        }
    }

    /** The build number is a formatted resource, so every locale keeps its own word order. */
    @Test
    fun versionKeys_existInEveryActiveLocaleAndFormatTheBuildNumber() {
        localeDirectories().forEach { directory ->
            val values = stringsOf(directory)
            assertNotNull("version is missing from ${directory.name}", values["version"])
            val build = values["version_with_build"]
                ?: error("version_with_build is missing from ${directory.name}")
            assertTrue(
                "version_with_build must format the build number in ${directory.name}: $build",
                build.contains("%2\$d")
            )
        }
    }

    private fun settingsSources(): List<File> {
        val sourceRoot = File("src/main/java/com/rafaelpaula/beamdocs/settings/ui")
        require(sourceRoot.isDirectory) { "settings sources must be resolved module-relatively" }
        return sourceRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
    }

    private fun localeDirectories(): List<File> {
        val resourceRoot = File("../../core/ui/src/main/res")
        require(resourceRoot.isDirectory) { "core:ui resources must be resolved explicitly" }
        return ACTIVE_LOCALE_DIRECTORIES.map(resourceRoot::resolve)
    }

    private fun appLocaleDirectories(): List<File> {
        val resourceRoot = File("../../app/src/main/res")
        require(resourceRoot.isDirectory) { "app resources must be resolved explicitly" }
        return ACTIVE_LOCALE_DIRECTORIES.map(resourceRoot::resolve)
    }

    private fun stringsOf(directory: File): Map<String, String> =
        STRING_PATTERN.findAll(directory.resolve("strings.xml").readText())
            .associate { match -> match.groupValues[1] to match.groupValues[2] }

    private companion object {
        val ACTIVE_LOCALE_DIRECTORIES = listOf(
            "values", "values-de", "values-es", "values-fr", "values-it", "values-nl", "values-pl", "values-pt"
        )
        // The App Lock row states its value through app_lock_desc; the old app_lock_state_on/off
        // pair was deleted in S2.7 once nothing rendered it, and the guard above keeps it out.
        val STATE_KEYS = listOf(
            "settings_my_signature_state_saved",
            "settings_my_signature_state_none"
        )
        // The footer is one localized sentence per locale, not a runtime concatenation. The
        // Debug/QA and About section labels went with the compact information architecture.
        val STRUCTURE_KEYS = listOf(
            "privacy_trust_footer",
            "settings_privacy_protection",
            "screenshots_allowed_title",
            "screenshots_allowed_desc",
            "screenshots_allowed_dialog_title",
            "screenshots_allowed_dialog_message",
            "screenshots_allowed_dialog_confirm",
            "version_with_build"
        )
        // Debug/QA subtitles are deliberately excluded: they are multi-sentence and never ship.
        val SUBTITLE_KEYS = STATE_KEYS + listOf(
            "settings_data_backup_desc"
        )
        val STRING_PATTERN = Regex("""<string\s+name="([^"]+)">([^<]*)</string>""")
    }
}
