package com.rafaelpaula.beamdocs.design

import com.rafaelpaula.beamdocs.architecture.KotlinSourceAnalyzer
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A modal sheet, a dialog frame and a dropdown menu are each one semantic
 * surface, so none of them may differ by feature.
 *
 * Before `BeamBottomSheet` existed the app shipped three sheet backgrounds and
 * two drag handles: twelve call sites repeated the contract by hand, four
 * spelled a different colour, and two left it to Material's defaults entirely.
 * Dialogs drifted the same way - Material's default `AlertDialog` beside the
 * hand-built destructive one, with a filled, a text or a coloured-text confirm
 * chosen per call site. Repeating a contract at every call site is what let them
 * drift, so the check is ownership rather than a per-file colour assertion.
 *
 * Calls are read from the parsed source, not from imports: a wildcard
 * `androidx.compose.material3.*` import names no component at all.
 */
class SharedSurfaceOwnershipTest {

    @Test
    fun `only the shared owners call the Material overlay components`() {
        val strays = productionKotlinSources().flatMap { file ->
            val path = file.invariantPath.substringAfter("${repositoryRoot.invariantPath}/")
            KotlinSourceAnalyzer.analyze(path, file.readText()).memberUsages
                .filter { usage -> !usage.isCallableReference && usage.receiver == null }
                .mapNotNull { usage ->
                    val owners = OverlayOwners[usage.name] ?: return@mapNotNull null
                    "${usage.name} in $path:${usage.line}".takeUnless { path in owners }
                }
        }

        assertTrue(
            "Overlays must go through BeamBottomSheet, BeamDialog, BeamDestructiveConfirmDialog, " +
                "BeamUnsavedChangesDialog, BeamDropdownMenu or BeamSnackbarHost: $strays",
            strays.isEmpty()
        )
    }

    @Test
    fun `the shared sheet component is discoverable and names the full contract`() {
        assertOwnerNames(
            SheetOwner,
            "dragHandle = { BeamBottomSheetDragHandle() }",
            "containerColor = BeamDialogTokens.container",
            "contentColor = palette.text",
            "topStart = BeamUi.sheetTopRadius"
        )
    }

    @Test
    fun `every dialog renders through the one frame`() {
        assertOwnerNames(
            DialogFrameOwner,
            "color = BeamDialogTokens.container",
            "shape = MaterialTheme.shapes.extraLarge",
            "BeamDialogConfirmTone.Destructive -> palette.danger to palette.dangerCont"
        )
        assertOwnerNames(DialogOwner, "containerColor = palette.primary,", "contentColor = palette.onPrimary,")
        assertOwnerNames(DestructiveDialogOwner, "containerColor = palette.error,", "contentColor = palette.onError,")
        listOf(DialogOwner, DestructiveDialogOwner, UnsavedChangesDialogOwner).forEach { owner ->
            assertOwnerNames(owner, "BeamDialogFrame(")
        }
    }

    /**
     * A field in a dialog is `BeamDialogTextField` (`okna-b-pola`): label above the box, one outline and
     * one error row. The new-folder sheet uses it too (`arkusze-b`). The two surfaces that still draw
     * Material's field are no dialogs.
     */
    @Test
    fun `no dialog goes back to the raw Material text field`() {
        val strays = productionKotlinSources().map { file ->
            file.invariantPath.substringAfter("${repositoryRoot.invariantPath}/") to file.readText()
        }.filter { (path, source) ->
            KotlinSourceAnalyzer.analyze(path, source).memberUsages.any { it.name == "OutlinedTextField" && it.receiver == null }
        }.map { (path, _) -> path.substringAfterLast('/') }

        assertTrue("OutlinedTextField in $strays", RawTextFieldSurfaces.containsAll(strays))
    }

    /**
     * Foldery groups, the Settings sections and the Pro card are one group surface. Each takes its
     * fill and outline from `BeamSurface`, so light and dark mode cannot drift apart per screen.
     */
    @Test
    fun `every row group takes its fill and outline from BeamSurface`() {
        listOf(FolderGroupOwner, SettingsSectionOwner, SettingsProCardOwner).forEach { owner ->
            assertOwnerNames(owner, "BeamSurface.groupContainer", "BeamSurface.groupBorder")
        }
    }

    /**
     * The Start list header uses primary text and only its view-all action keeps the action colour.
     * Detail's action bar keeps the docked surface: the page background with a top hairline in light
     * mode, its own graphite in dark mode. The shell's band left it in slice 2.3a for its own
     * `bottomShellSurface` role, without a line.
     */
    @Test
    fun `bottom navigation and the Start list header follow the list colour hierarchy`() {
        assertOwnerNames(
            BottomBarSurfaceOwner,
            "BeamBottomBarSurface(color = BottomShellSurfaceDark, line = null)",
            "BeamBottomBarSurface(color = MaterialTheme.colorScheme.background, line = palette.bottomNavBorder)"
        )
        // Detail's editor band keeps the shared surface (its reading docks float since `podglad-b-screen`);
        // the shell's band reads its own role since slice 2.3a.
        assertOwnerNames(DetailActionBarOwner, "beamBottomBarSurface()", "drawBeamBottomBarSurface(")
        assertOwnerNames(BottomNavOwner, "val color = BeamColors.current.bottomShellSurface")
        val slot = ownerSource(BottomNavOwner)
        listOf("beamBottomBarSurface", "drawBeamBottomBarSurface", "bottomNavBorder").forEach { fragment ->
            assertTrue("$BottomNavOwner must not paint $fragment on the shell band.", !slot.contains(fragment))
        }
        assertOwnerNames(RecentDocumentsHeaderOwner, "titleColor = BeamColors.current.textPrimary")
    }

    /**
     * The selection bar is a pill on the tabs' container in both modes (2026-12 selection bar B, slice
     * 2.3b; supersedes the 2026-09-19 light floating island and the 2026-09-30 flat dark bar), its
     * actions in `selection-bar-content`: no floating surface, no light/dark branch, and the Sage
     * selection fill, its outline and the mode caption it used to carry must not return.
     */
    @Test
    fun `the selection action bar is a pill on the tabs container without selection chrome`() {
        assertOwnerNames(BulkActionBarOwner, ".background(BeamColors.current.bottomNavContainer, pillShape)")
        assertOwnerNames(BulkActionBarOwner, "tint = BeamColors.current.selectionBarContent")
        val source = ownerSource(BulkActionBarOwner)
        listOf(
            "surfaceFloating", "isDark", "selectedContainer", "selectedBorder", "bulk_selection_caption"
        ).forEach { fragment ->
            assertTrue(
                "$BulkActionBarOwner must not draw $fragment on the selection bar.",
                !source.contains(fragment)
            )
        }
    }

    /**
     * The shell's tab pill takes its fill, lift and shape application from one `:core:ui` owner; the
     * caller keeps only the geometry. Reading `bottomNavContainer` or painting the shadow in
     * `BottomNavTabs` again would let the pill drift from the owner. Detail's dock capsule is the owner's
     * second caller (`podglad-b-screen`, next test).
     */
    @Test
    fun `the tab pill reads its surface only through the one owner`() {
        assertOwnerNames(
            TabPillSurfaceOwner,
            "BeamColors.current.bottomNavContainer",
            "shadow(elevation = BeamUi.fabElevation, shape = shape, clip = false)",
            ".background(container, shape)"
        )
        assertOwnerNames(TabPillOwner, ".beamTabPillSurface(pillShape)")
        val tabs = ownerSource(TabPillOwner)
        listOf("bottomNavContainer", ".shadow(", "fabElevation").forEach { fragment ->
            assertTrue("$TabPillOwner must not paint the pill itself: $fragment.", !tabs.contains(fragment))
        }
    }

    /**
     * Detail's reading, opening and Original docks float in one capsule (`podglad-b-screen`, scope row 9 / F33)
     * on the tab pill's surface, read only through `beamTabPillSurface`; the capsule keeps only its geometry.
     * The editor's tool bar keeps the docked band.
     */
    @Test
    fun `Detail's floating docks read the tab pill surface only through the one owner`() {
        assertOwnerNames(DetailDockOwner, ".beamTabPillSurface(shape)")
        val capsule = ownerSource(DetailDockOwner)
        listOf("bottomNavContainer", ".shadow(", "fabElevation", ".background(", "drawBeamBottomBarSurface").forEach { fragment ->
            assertTrue("$DetailDockOwner must not paint the capsule itself: $fragment.", !capsule.contains(fragment))
        }
        DetailDockCallers.forEach { caller ->
            val source = ownerSource(caller)
            assertTrue("$caller must draw its dock in DetailDockCapsule.", source.contains("DetailDockCapsule("))
            assertTrue("$caller must not draw the docked band.", !source.contains("DetailRailShell("))
        }
        assertOwnerNames(DetailEditorToolbarOwner, "DetailRailShell(")
        assertTrue("The editor keeps its band.", !ownerSource(DetailEditorToolbarOwner).contains("DetailDockCapsule("))
    }

    /**
     * Start lost the shared 8 dp under the status bar when its header left the list
     * (2026-09-24), so switching tabs moved the header. Every top-level destination
     * header now sits in the one frame instead of restating it.
     */
    @Test
    fun `every top-level destination header sits in the shared frame`() {
        assertOwnerNames(HeaderFrameOwner, ".stableStatusBarsPadding()", ".padding(top = BeamUi.space8)")
        val frame = ownerSource(HeaderFrameOwner)
        listOf("statusBars", "systemBars", "safeDrawing", "safeContent").forEach { fragment ->
            assertTrue("$HeaderFrameOwner must not read $fragment.", !frame.contains(fragment))
        }
        RootTopBarOwners.forEach { owner ->
            val calls = KotlinSourceAnalyzer.analyze(owner, ownerSource(owner)).memberUsages
                .filter { usage -> !usage.isCallableReference }
                .map { usage -> usage.name }
            assertTrue("$owner must render its header in BeamTopLevelHeaderFrame.", "BeamTopLevelHeaderFrame" in calls)
        }
    }

    /**
     * A system bar hidden by an activity on top (the ML Kit scanner) must not resize the hidden
     * shell (2026-12-01, `start-scan-cancel-offset`): the bottom slot, Scan's place and the shell
     * snackbar read the navigation bar only through `BeamSystemBarInsets.kt`.
     */
    @Test
    fun `the bottom shell reads the navigation bar only through the stable insets`() {
        assertOwnerNames(BottomNavOwner, ".stableNavigationBarsPadding()")
        assertOwnerNames(ShellChromeOwner, ".stableNavigationBarsPadding()", "stableNavigationBarsBottom()")
        listOf(BottomNavOwner, ShellChromeOwner).forEach { owner ->
            val source = ownerSource(owner)
            listOf("navigationBars", "systemBars", "safeDrawing", "safeContent").forEach { fragment ->
                assertTrue("$owner must not read $fragment.", !source.contains(fragment))
            }
        }
    }

    private fun assertOwnerNames(ownerPath: String, vararg fragments: String) {
        val source = ownerSource(ownerPath)
        fragments.forEach { fragment ->
            assertTrue(
                "$ownerPath must own its $fragment, or call sites will restate it.",
                source.contains(fragment)
            )
        }
    }

    private fun ownerSource(ownerPath: String): String {
        val owner = repositoryRoot.resolve(ownerPath.replace("/", File.separator))
        assertTrue("The shared owner is missing: $ownerPath", owner.isFile)
        return owner.readText()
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

    private val File.invariantPath: String
        get() = path.replace(File.separatorChar, '/')

    companion object {
        private const val Components = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components"
        private const val SheetOwner = "$Components/BeamBottomSheet.kt"
        private const val DialogFrameOwner = "$Components/BeamDialogFrame.kt"
        private const val DialogOwner = "$Components/BeamDialog.kt"
        private const val DestructiveDialogOwner = "$Components/BeamDestructiveConfirmDialog.kt"
        private const val UnsavedChangesDialogOwner = "$Components/BeamUnsavedChangesDialog.kt"
        private const val SnackbarOwner = "$Components/BeamSnackbarHost.kt"

        private const val HeaderFrameOwner = "$Components/BeamRootHeader.kt"
        private const val DocumentLists = "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list"
        private val RootTopBarOwners = listOf(
            "$DocumentLists/home/HomeTopBar.kt",
            "$DocumentLists/components/DocumentsRootTopBars.kt",
            "feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsScreen.kt"
        )

        private const val FolderGroupOwner =
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/components/FolderHubGroupSurface.kt"
        private const val BottomNavOwner =
            "app/src/main/java/com/rafaelpaula/beamdocs/navigation/BottomShellSlot.kt"
        private const val ShellChromeOwner =
            "app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppShellChrome.kt"
        private const val DetailActionBarOwner =
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailRailShell.kt"
        private const val BottomBarSurfaceOwner =
            "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamBottomBarSurface.kt"
        private const val RecentDocumentsHeaderOwner =
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/RecentDocumentsSection.kt"
        private const val TabPillSurfaceOwner = "$Components/BeamTabPillSurface.kt"
        private const val DetailComponents =
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components"
        private const val DetailDockOwner = "$DetailComponents/DetailDockCapsule.kt"
        private const val DetailEditorToolbarOwner = "$DetailComponents/DetailEditorToolbar.kt"
        private val DetailDockCallers = listOf(
            "$DetailComponents/DetailActionRail.kt",
            "$DetailComponents/DetailOpeningContent.kt",
            "$DetailComponents/DetailOriginalDock.kt"
        )
        private const val TabPillOwner = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/BottomNavTabs.kt"
        private const val BulkActionBarOwner =
            "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/BulkActionBar.kt"
        private const val SettingsUi ="feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui"
        private const val SettingsSectionOwner = "$SettingsUi/SettingsGroupedRow.kt"
        private const val SettingsProCardOwner = "$SettingsUi/SettingsProCard.kt"

        /**
         * The date and time pickers keep their own container: the calendar grid
         * cannot reflow, so that dialog scales its density to fit a narrow window
         * instead of taking the shared frame's width. Signature drawing is a
         * full-screen canvas that only borrows a dialog window, not a message.
         */
        private const val ReminderPickers =
            "ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/DocumentReminderUi.kt"
        private const val SignatureCanvas =
            "feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/DrawSignatureDialog.kt"

        private val OverlayOwners: Map<String, Set<String>> = mapOf(
            "ModalBottomSheet" to setOf(SheetOwner),
            "AlertDialog" to emptySet(),
            "BasicAlertDialog" to setOf(ReminderPickers),
            "DatePickerDialog" to emptySet(),
            "Dialog" to setOf(DialogFrameOwner, SignatureCanvas),
            "DropdownMenu" to setOf("$Components/BeamMenuRow.kt"),
            "SnackbarHost" to setOf(SnackbarOwner),
            "Snackbar" to setOf(SnackbarOwner)
        )

        private val RawTextFieldSurfaces = setOf(
            "DetailSmartSuggestionSection.kt",
            "SigningTextDraftPanel.kt"
        )

        private val ProductionRoots = listOf("app", "core", "data", "domain", "feature", "ui")

        private val repositoryRoot: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { parent ->
            parent.parentFile
        }.filterNotNull()
            .first { root -> root.resolve("settings.gradle.kts").isFile }
    }
}
