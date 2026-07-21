package com.rafaelpaula.beamdocs.design

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMigrationGuardTest {

    @Test
    fun `legacy accent premium and processing color roles do not increase`() {
        val productionSources = productionKotlinSources()

        val actual = mapOf(
            "accent" to countMatches(productionSources, LegacyAccentRegex),
            "premium" to countMatches(productionSources, LegacyPremiumRegex),
            "processing" to countMatches(productionSources, LegacyProcessingRegex)
        )

        actual.forEach { (role, count) ->
            val baseline = LegacyRoleBaseline.getValue(role)
            assertTrue(
                "Legacy $role color role usages increased to $count; baseline is $baseline.",
                count <= baseline
            )
        }
    }

    @Test
    fun `migrated slice screens keep their approved semantic color roles`() {
        val paywall = source("app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui/PaywallScreen.kt")
        assertDoesNotContain(paywall, "primaryContainer")
        assertDoesNotContain(paywall, "palette.primary")
        assertContains(paywall, "palette.secondaryCont")
        assertContains(paywall, "containerColor = MaterialTheme.colorScheme.primary")

        val smartSuggestion = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailSmartSuggestionSection.kt"
        )
        assertDoesNotContain(smartSuggestion, "palette.primary")
        assertDoesNotContain(smartSuggestion, "MaterialTheme.colorScheme.primary")
        assertContains(smartSuggestion, "palette.secondaryCont")
        assertContains(smartSuggestion, "palette.secondary")

        val detailOcr = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailOcrSection.kt"
        )
        assertDoesNotContain(detailOcr, ".tertiary")
        assertContains(detailOcr, "OcrStatus.PENDING -> Triple(BeamIcons.Processing, palette.secondary")
        assertContains(detailOcr, "OcrStatus.PROCESSING -> Triple(BeamIcons.Processing, palette.secondary")
        assertContains(detailOcr, "OcrStatus.DONE -> Triple(BeamIcons.Success, palette.success")
        assertContains(detailOcr, "OcrStatus.NO_TEXT -> Triple(BeamIcons.Warning, palette.warning")
        assertContains(detailOcr, "OcrStatus.FAILED -> Triple(BeamIcons.Error, palette.error")

        val detailHeader = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailHeader.kt"
        )
        val documentInfo = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DocumentInfoSection.kt"
        )
        listOf(detailHeader, documentInfo).forEach { signedSource ->
            assertDoesNotContain(signedSource, "palette.secondary")
            assertDoesNotContain(signedSource, "MaterialTheme.colorScheme.secondary")
            assertContains(signedSource, "palette.success")
        }

        val folderHub = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/FolderHubContent.kt"
        )
        assertMatches(
            folderHub,
            Regex("""private fun attentionStatusContainerColor\(palette: BeamPalette\): Color\s*=\s*palette\.warningCont""")
        )
        assertMatches(
            folderHub,
            Regex("""private fun attentionIconContainerColor\(palette: BeamPalette\): Color\s*=\s*palette\.warningCont""")
        )
        assertMatches(
            folderHub,
            Regex("""private fun attentionBorderColor\(palette: BeamPalette\): Color\s*=\s*palette\.warning\.copy""")
        )
        assertMatches(
            folderHub,
            Regex("""private fun attentionContentColor\(palette: BeamPalette\): Color\s*=\s*palette\.warning""")
        )
        assertMatches(
            folderHub,
            Regex("""private fun folderPrimaryContentColor\(palette: BeamPalette\): Color\s*=\s*palette\.iconSecondary""")
        )

        val postScanSmartHint = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/components/SmartHintRow.kt"
        )
        assertDoesNotContain(postScanSmartHint, "palette.primary")
        assertDoesNotContain(postScanSmartHint, "palette.primaryCont")
        assertDoesNotContain(postScanSmartHint, "palette.onPrimary")
        assertNoMaterialColorRoles(postScanSmartHint, "primary", "primaryContainer", "onPrimary")
        assertContains(postScanSmartHint, "color = palette.secondaryCont")
        assertContains(postScanSmartHint, "color = palette.secondary")
        assertContains(postScanSmartHint, "palette.onSecondary")

        val homeFolders = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/FoldersSection.kt"
        )
        assertNoMaterialColorRoles(homeFolders, "primary", "secondary", "tertiary")
        assertDoesNotContain(homeFolders, "scheme.primary")
        assertDoesNotContain(homeFolders, "scheme.secondary")
        assertDoesNotContain(homeFolders, "scheme.tertiary")
        assertDoesNotContain(homeFolders, "folderAccentColor")
        assertContains(homeFolders, "val folderIconColor = palette.iconSecondary")
    }

    @Test
    fun `core palette keeps the slice five semantic and grayscale contract`() {
        val colorTokens = source("core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Color.kt")
        assertContains(colorTokens, "ProcessingLight = SecondaryLight")
        assertContains(colorTokens, "ProcessingDark = SecondaryDark")
        assertContains(colorTokens, "PremiumLight = SecondaryLight")
        assertContains(colorTokens, "PremiumDark = SecondaryDark")
        assertContains(colorTokens, "AccentLight = SecondaryLight")
        assertContains(colorTokens, "AccentDark = ProcessingDark")

        val detailOcr = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailOcrSection.kt"
        )
        assertTrue("OCR statuses need icon structure, not color alone.", detailOcr.contains("BeamIcons.Warning"))
        assertTrue("OCR statuses need icon structure, not color alone.", detailOcr.contains("BeamIcons.Error"))
        assertTrue("OCR statuses need icon structure, not color alone.", detailOcr.contains("BeamIcons.Success"))
        assertTrue("OCR statuses need localized text, not color alone.", detailOcr.contains("stringResource(labelRes)"))

        val ocrViewer = source(
            "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/OcrTextViewerDialog.kt"
        )
        assertDoesNotContain(ocrViewer, "highlightColor = palette.primary")
        assertDoesNotContain(ocrViewer, "contentColor = palette.primary")
        assertDoesNotContain(ocrViewer, "color = palette.primary")
        assertNoMaterialColorRoles(ocrViewer, "primary", "primaryContainer", "onPrimary")
        assertContains(ocrViewer, "highlightColor = palette.secondary")
        assertContains(ocrViewer, "contentColor = palette.secondary")
    }

    private fun productionKotlinSources(): List<File> =
        ProductionRoots.flatMap { rootName ->
            repositoryRoot.resolve(rootName)
                .walkTopDown()
                .filter { file ->
                    file.isFile &&
                        file.extension == "kt" &&
                        file.invariantPath.contains("/src/main/") &&
                        !file.invariantPath.contains("/build/")
                }
                .toList()
        }

    private fun countMatches(files: List<File>, regex: Regex): Int =
        files.sumOf { file -> regex.findAll(file.readText()).count() }

    private fun source(relativePath: String): String =
        repositoryRoot.resolve(relativePath.replace("/", File.separator)).readText().replace("\r\n", "\n")

    private fun assertContains(source: String, expected: String) {
        assertTrue("Expected source to contain: $expected", source.contains(expected))
    }

    private fun assertDoesNotContain(source: String, unexpected: String) {
        assertFalse("Unexpected source fragment: $unexpected", source.contains(unexpected))
    }

    private fun assertNoMaterialColorRoles(source: String, vararg roles: String) {
        roles.forEach { role ->
            assertDoesNotContain(source, "MaterialTheme.colorScheme.$role")
        }
    }

    private fun assertMatches(source: String, expected: Regex) {
        assertTrue("Expected source to match: ${expected.pattern}", expected.containsMatchIn(source))
    }

    private val File.invariantPath: String
        get() = invariantSeparatorsPath

    private val File.invariantSeparatorsPath: String
        get() = path.replace(File.separatorChar, '/')

    companion object {
        private val ProductionRoots = listOf("app", "core", "data", "domain", "feature", "ui")

        private val LegacyRoleBaseline = mapOf(
            "accent" to 8,
            "premium" to 12,
            "processing" to 14
        )

        private val LegacyAccentRegex = Regex(
            """\.(accent|accentCont)\b|\b(AccentLight|AccentDark|AccentContainerLight|AccentContainerDark)\b"""
        )
        private val LegacyPremiumRegex = Regex(
            """\.(premium|premiumCont|premiumBorder|onPremium)\b|\b(PremiumLight|PremiumDark|PremiumContainerLight|PremiumContainerDark|PremiumTextLight|PremiumTextDark)\b"""
        )
        private val LegacyProcessingRegex = Regex(
            """\.(processing|processingCont)\b|\b(ProcessingLight|ProcessingDark|ProcessingContainerLight|ProcessingContainerDark)\b"""
        )

        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
