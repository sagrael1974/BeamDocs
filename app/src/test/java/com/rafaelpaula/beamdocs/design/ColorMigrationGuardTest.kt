package com.rafaelpaula.beamdocs.design

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMigrationGuardTest {

    @Test
    fun `legacy accent premium and processing color roles are not production tokens`() {
        val productionSources = productionKotlinSources()

        val actual = mapOf(
            "accent" to countMatches(productionSources, LegacyAccentRegex),
            "premium" to countMatches(productionSources, LegacyPremiumRegex),
            "processing" to countMatches(productionSources, LegacyProcessingRegex)
        )

        actual.forEach { (role, count) ->
            assertEquals("Legacy $role color role must not exist in production token APIs.", 0, count)
        }
    }

    @Test
    fun `migrated slice screens keep their approved semantic color roles`() {
        val paywallSources = paywallSources()
        assertTrue(
            "Paywall sources must be discoverable for the color guard.",
            paywallSources.size >= 5
        )
        paywallSources.forEach { paywallSource ->
            assertDoesNotContain(paywallSource, "primaryContainer")
            assertDoesNotContain(paywallSource, "palette.primary")
        }
        assertContains(
            source("app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui/PaywallHeader.kt"),
            "palette.secondaryCont"
        )
        assertContains(
            source("app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui/PaywallBottomBar.kt"),
            "containerColor = MaterialTheme.colorScheme.primary"
        )

        val smartSuggestion = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailSmartSuggestionSection.kt"
        )
        assertDoesNotContain(smartSuggestion, "palette.primary")
        assertDoesNotContain(smartSuggestion, "MaterialTheme.colorScheme.primary")
        // Smart suggestions carry their own Iris mark (2026-10-09), not Steel.
        assertContains(smartSuggestion, "tint = palette.smart,")

        // The detail entry to that sheet is the card above the rail: a neutral
        // surface whose Smart mark and review label use Iris, never the primary
        // role - the same pairing as the PostScan strip.
        val smartTray = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailSmartSuggestionTray.kt"
        )
        assertDoesNotContain(smartTray, "palette.primary")
        assertDoesNotContain(smartTray, "MaterialTheme.colorScheme.primary")
        assertContains(smartTray, ".background(palette.surface)")
        assertContains(smartTray, ".background(palette.smartCont, ")
        assertContains(smartTray, "color = BeamColors.current.smart")
        assertContains(smartTray, "tint = palette.smart,")

        // The extracted `DetailOcrSection` is gone; the detail screen renders OCR
        // status as an inline chip whose mapping now lives in
        // `DetailOcrStatusPresentation.kt` and is pinned behaviourally by
        // `DetailOcrStatusPresentationTest`. Only the "no tertiary role" rule
        // still needs a file guard here — and it covers the whole detail tree,
        // screen and extracted panels alike, so the next extraction cannot slip a
        // surface out from under it.
        val detailSources = detailSources()
        assertTrue(
            "Detail sources must be discoverable for the color guard.",
            detailSources.size >= 10
        )
        detailSources.forEach { detailSource ->
            assertDoesNotContain(detailSource, ".tertiary")
        }

        // `DetailHeader.kt` carried the signed marker and had no call site for
        // months - the guard was pinning dead code. The marker now sits beside the
        // detail title, and success is still the role that says "signed".
        val detailTitle = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreenParts.kt"
        )
        listOf(detailTitle).forEach { signedSource ->
            assertDoesNotContain(signedSource, "palette.secondary")
            assertDoesNotContain(signedSource, "MaterialTheme.colorScheme.secondary")
            assertContains(signedSource, "palette.success")
        }

        // The organizer redesign inlined the former attention-panel helpers into the
        // shortcut pills and folder rows, but the approved semantic roles must survive:
        // secondary ink for folder/system content and the muted neutral surface for
        // status containers. The pills live in
        // `folders/components/FolderHubShortcutRow.kt`.
        val folderShortcutRow = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubShortcutRow.kt"
        )
        assertMatches(
            folderShortcutRow,
            Regex("""tint = palette\.iconSecondary""")
        )
        // 2026-09-21 superseded the flat `surfaceMuted` pill: the fill is a gradient
        // from a quiet blue-grey (Unsortiert) or sage (Fristen) tint into the group
        // surface. The roles are pinned so the tint cannot drift to amber.
        assertMatches(
            folderShortcutRow,
            Regex("""UNFILED -> palette\.secondaryCont""")
        )
        assertMatches(
            folderShortcutRow,
            Regex("""REMINDERS -> palette\.primaryCont""")
        )
        assertMatches(
            folderShortcutRow,
            Regex("""BeamSurface\.groupContainer""")
        )
        // 2026-09-30 readability: the shared badge owns the full number; shortcuts
        // keep their primary/secondary mapping and never use warning for existence.
        assertContains(folderShortcutRow, "BeamCountBadge(")
        assertContains(folderShortcutRow, "count = presentation.visibleCount")
        assertContains(folderShortcutRow, "UNFILED -> BeamCountBadgeVariant.Secondary")
        assertContains(folderShortcutRow, "REMINDERS -> BeamCountBadgeVariant.Primary")
        val countBadge = source(
            "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamCountBadge.kt"
        )
        assertContains(countBadge, "text = count.toString()")
        // 2026-09-30 evening: tonal containers replace the solid primary/secondary fills.
        assertContains(countBadge, "Primary -> primaryCont to onPrimaryCont")
        assertContains(countBadge, "Secondary -> secondaryCont to onSecondaryCont")
        assertDoesNotContain(folderShortcutRow, "palette.warning")

        // The secondary-ink rule for folder content belongs to the folder hub, not to
        // one file in it: `805e48ee` moved the row rendering into
        // `FolderHubRowContent.kt` and left this guard pointing at the old owner. It
        // now searches the whole hub, so the next extraction cannot break it either.
        val folderIcon = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubFolderIcon.kt"
        )
        assertMatchesAnyOf(
            folderHubSources(),
            Regex("""val folderAccentContent\s*=\s*palette\.iconSecondary""")
        )
        assertMatches(
            folderIcon,
            Regex("""tint = palette\.iconSecondary""")
        )
        assertMatches(
            folderIcon,
            // 2026-09-30: surfaceMuted is the dark group fill itself; the tile vanished.
            Regex("""color = BeamSurface\.groupInset""")
        )
        // The prohibition covers the whole folder hub, screen and extracted parts alike.
        val folderHubSources = folderHubSources()
        assertTrue(
            "Folder hub sources must be discoverable for the color guard.",
            folderHubSources.size >= 10
        )
        folderHubSources.forEach { folderSource ->
            assertDoesNotContain(folderSource, ".background(palette.error")
            assertDoesNotContain(folderSource, ".background(palette.primary")
        }

        val postScanSmartHint = source(
            "feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/components/SmartReviewStrip.kt"
        )
        assertDoesNotContain(postScanSmartHint, "palette.primary")
        assertDoesNotContain(postScanSmartHint, "palette.primaryCont")
        assertDoesNotContain(postScanSmartHint, "palette.onPrimary")
        assertNoMaterialColorRoles(postScanSmartHint, "primary", "primaryContainer", "onPrimary")
        assertContains(postScanSmartHint, "color = palette.smartCont")
        assertContains(postScanSmartHint, "color = palette.smart")
        // The icon chip is a tinted container, not a filled one, so its ink is
        // the Iris `smart` itself - same pairing the detail Smart card uses. Pin
        // the tint so the ink cannot silently drop to a neutral.
        assertContains(postScanSmartHint, "tint = palette.smart,")
    }

    @Test
    fun `core palette keeps the final semantic and grayscale contract`() {
        val colorTokens = source("core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Color.kt")
        assertContains(colorTokens, "BadgeProcessingContainerLight = SecondaryContainerLight")
        assertContains(colorTokens, "BadgeProcessingContentLight = SecondaryLight")
        assertContains(colorTokens, "BadgeProcessingContainerDark = SecondaryContainerDark")
        assertContains(colorTokens, "BadgeProcessingContentDark = SecondaryDark")

        // The inline OCR chip carries one icon for every status, so the
        // non-color channel is its localized label - one string per status.
        // `DetailOcrStatusPresentationTest` asserts the full table; this only
        // pins that the mapping still lives in its own file.
        val detailOcrStatus = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DetailOcrStatusPresentation.kt"
        )
        listOf(
            "OcrStatus.DONE -> R.string.detail_meta_text_detected",
            "OcrStatus.PROCESSING -> R.string.detail_meta_ocr_running",
            "OcrStatus.FAILED -> R.string.detail_meta_ocr_failed",
            "OcrStatus.NONE -> R.string.detail_meta_no_text"
        ).forEach { mapping ->
            assertTrue(
                "OCR statuses need localized text, not color alone: $mapping",
                detailOcrStatus.contains(mapping)
            )
        }

        val ocrViewer = source(
            "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/OcrTextViewer.kt"
        )
        assertDoesNotContain(ocrViewer, "highlightColor = palette.primary")
        assertDoesNotContain(ocrViewer, "contentColor = palette.primary")
        assertDoesNotContain(ocrViewer, "color = palette.primary")
        assertNoMaterialColorRoles(ocrViewer, "primary", "primaryContainer", "onPrimary")
        assertContains(ocrViewer, "highlightColor = palette.secondary")
        assertContains(ocrViewer, "contentColor = palette.secondary")
    }

    /**
     * Audit item A05. Alpha composites against whatever is behind the text, so a
     * faded `onSurfaceVariant` measured 3.1:1 on the app background and 3.6:1 on
     * the hint surface - both under 4.5:1 in light mode. The list's readable
     * helper text therefore carries no alpha at all. The decorative empty-state
     * glyph is exempt: it is `contentDescription = null` and carries no meaning.
     * `LightModePaletteContractTest` keeps the measured ratios.
     */
    @Test
    fun `document list helper text carries no alpha`() {
        val documentsList = source(
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/components/DocumentsList.kt"
        )

        val fadedTextColors = Regex("""color = [^,\n]*\.copy\(alpha""")
            .findAll(documentsList)
            .map { match -> match.value }
            .toList()
        assertTrue(
            "Readable helper text must not be faded with alpha: $fadedTextColors",
            fadedTextColors.isEmpty()
        )

        assertContains(documentsList, "tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)")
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

    private fun detailSources(): List<String> = sourcesUnder(
        "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail"
    )

    private fun folderHubSources(): List<String> = sourcesUnder(
        "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders"
    )

    private fun paywallSources(): List<String> = sourcesUnder(
        "app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui"
    )

    private fun sourcesUnder(relativePath: String): List<String> {
        val root = repositoryRoot.resolve(relativePath.replace("/", File.separator))
        return root.walkTopDown()
            .filter { file -> file.isFile && file.extension == "kt" }
            .map { file -> file.readText().replace("\r\n", "\n") }
            .toList()
    }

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

    private fun assertMatchesAnyOf(sources: List<String>, expected: Regex) {
        assertTrue(
            "No source in the scanned set matches: ${expected.pattern}",
            sources.any { source -> expected.containsMatchIn(source) }
        )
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
