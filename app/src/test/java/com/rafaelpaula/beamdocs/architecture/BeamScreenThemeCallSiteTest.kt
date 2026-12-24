package com.rafaelpaula.beamdocs.architecture

import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableReferenceExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Where a screen opts into its design (Redesign B step 2, `docs/design.md` -> Screen opt-in
 * (step 2)). Every `BeamScreenTheme` call in the shipped and debug Kotlin of every module names its
 * screen as a literal `BeamScreen.X`; Start has exactly one wrapper, inside the `Routes.DOCUMENTS`
 * destination lambda of `DocumentListDestinations.kt`, around its `DocumentsRoute`; since S3-B1
 * Folders (Dokumenty) has exactly one inside the `Routes.FOLDERS` destination and DocumentList (the
 * nested list route) exactly one inside the `Routes.DOCUMENT_LIST` destination, each around its
 * `DocumentsRoute`, and no `DocumentsRoute` call sits outside the wrapper of its destination; since `terminy-b`
 * Reminders (Terminy) has exactly one inside the `Routes.DUE_DATES` destination around `DocumentRemindersRoute`, which is
 * called nowhere else; Search has
 * exactly one, in `DocumentsSearchOverlayHost.kt`, around its `SearchOverlay`; Shell has exactly one, the
 * body of `ShellTheme` in `ShellTheme.kt`, called around the shell parts and, since slice 2.3c, once in
 * `ScanFlowCovers.kt` by `ScanCoverSurface`, which never encloses the review handoff curtain, and, since
 * Options in B C1, once in `AppLockGate.kt` by `AppLockGate` around `LockGateSurface` alone; since
 * `postscan-b-screen` PostScan has exactly one, the body of `PostScanTheme` in `PostScanTheme.kt`, and
 * `PostScanTheme` is called exactly three times: once inside each PostScan destination of
 * `PostScanDestinations.kt` around that destination's route (`PostScanReviewRoute`,
 * `PostScanReviewSessionRoute`) and once in `ScanFlowCovers.kt` around `PostScanReviewHandoffSurface`,
 * and none of those callees is called there outside it; since `podglad-b-screen` Detail has exactly one
 * inside the `Routes.DOCUMENT_DETAIL` destination of `DocumentWorkspaceDestinations.kt` around
 * `DocumentDetailRoute`, which is called nowhere else, so the hosted Fill-and-sign editor renders
 * Detail's design (FillSign has no wrapper); since `opcje-b-optin` Settings has exactly one, the body of
 * `SettingsTheme` in `SettingsTheme.kt`, and `SettingsTheme` is called exactly four times, once inside each
 * Settings destination of `ShellDestinations.kt` around its route (the root inside `TopLevelDestination`,
 * and the signature destination also around `DrawSignatureDialog`); no other screen has a wrapper yet. A screen
 * slice that adds a wrapper adds its rule here.
 *
 * Limits of a parse without type resolution: names are matched as written, with import aliases of
 * `BeamScreenTheme` and `BeamScreen` followed. A wrapper reached through a function reference is
 * reported, not followed; a fully qualified `BeamScreen` receiver is reported as not a literal.
 */
class BeamScreenThemeCallSiteTest {

    @Test
    fun productionWrappersSitWhereTheRegistryExpects() {
        val files = ProductionSourceCorpus.files(listOf("main", "release", "debug")).map { file ->
            val key = file.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath
            Source(key, KotlinSourceAnalyzer.parse(key, file.readText()))
        }
        assertEquals("BeamScreenTheme call sites", emptyList<String>(), violations(files))
    }

    @Test
    fun theGateAcceptsTheValidShapeAndAnAliasedScreenType() {
        assertEquals(emptyList<String>(), violations(listOf(destinations(), host(), shellTheme(), postScanTheme(), settingsTheme(), workspace())))
        val aliased = destinations(
            imports = "import $THEME.BeamScreen as Screen\nimport $THEME.BeamScreenTheme",
            start = "BeamScreenTheme(Screen.Start) { DocumentsRoute(entry = home) }"
        )
        assertEquals(emptyList<String>(), violations(listOf(aliased, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace())))
    }

    @Test
    fun theGateFailsForAWrapperOutsideTheStartDestination() {
        val moved = destinations(
            start = "DocumentsRoute(entry = home)",
            list = "BeamScreenTheme(BeamScreen.Start) { DocumentsRoute(entry = list) }"
        )
        assertTrue(violations(listOf(moved, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace())).any { "outside the Routes.DOCUMENTS destination" in it })
    }

    @Test
    fun theGateFailsForAWrapperThatDoesNotEncloseTheRoute() {
        val sibling = destinations(start = "BeamScreenTheme(BeamScreen.Start) { }\nDocumentsRoute(entry = home)")
        val problems = violations(listOf(sibling, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace()))
        assertTrue(problems.toString(), problems.any { "does not enclose DocumentsRoute" in it })
        assertTrue(problems.toString(), problems.any { "DocumentsRoute outside the Start wrapper" in it })
    }

    @Test
    fun theGateFailsForADestinationWrapperInTheWrongDestinationOrWithoutTheRoute() {
        val swapped = destinations(folders = "BeamScreenTheme(BeamScreen.DocumentList) { DocumentsRoute(entry = folders) }")
        val problems = violations(listOf(swapped, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace()))
        assertTrue(problems.toString(), problems.any { "DocumentList wrapper outside the Routes.DOCUMENT_LIST destination" in it })
        assertTrue(problems.toString(), problems.any { "Folders: 0 wrappers" in it })
        assertTrue(problems.toString(), problems.any { "DocumentsRoute outside the Folders wrapper" in it })

        val bare = destinations(list = "DocumentsRoute(entry = list)", folders = "DocumentsRoute(entry = folders)")
        val bareProblems = violations(listOf(bare, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace()))
        assertTrue(bareProblems.toString(), bareProblems.any { "DocumentsRoute outside the DocumentList wrapper" in it })
        assertTrue(bareProblems.toString(), bareProblems.any { "DocumentsRoute outside the Folders wrapper" in it })

        val sibling = destinations(folders = "BeamScreenTheme(BeamScreen.Folders) { }\nDocumentsRoute(entry = folders)")
        val siblingProblems = violations(listOf(sibling, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace()))
        assertTrue(siblingProblems.toString(), siblingProblems.any { "Folders wrapper does not enclose DocumentsRoute" in it })
    }

    @Test
    fun theGateFailsForAMissingOrDuplicatedTerminyWrapper() {
        val bare = destinations(reminders = "DocumentRemindersRoute(snackbarHostState = host)")
        val missing = violations(listOf(bare, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace()))
        assertTrue(missing.toString(), missing.any { "Reminders: 0 wrappers" in it })
        assertTrue(missing.toString(), missing.any { "DocumentRemindersRoute outside the Reminders wrapper" in it })

        val twice = destinations(
            reminders = "BeamScreenTheme(BeamScreen.Reminders) { BeamScreenTheme(BeamScreen.Reminders) { DocumentRemindersRoute() } }"
        )
        assertTrue(violations(listOf(twice, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace())).any { "Reminders: 2 wrappers" in it })

        val elsewhere = source(
            "feature/x/src/main/java/Elsewhere.kt",
            "package x\nfun E() { DocumentRemindersRoute() }"
        )
        assertTrue(violations(listOf(destinations(), host(), elsewhere, shellTheme(), postScanTheme(), settingsTheme(), workspace())).any { "outside $DESTINATIONS" in it })
    }

    @Test
    fun theGateFailsForAMissingMovedOrDuplicatedDetailWrapper() {
        val others = listOf(destinations(), host(), shellTheme(), postScanTheme(), settingsTheme())
        val bare = violations(others + workspace(detail = "DocumentDetailRoute(args = args)"))
        assertTrue(bare.toString(), bare.any { "Detail: 0 wrappers, expected 1" in it })
        assertTrue(bare.toString(), bare.any { "DocumentDetailRoute outside the Detail wrapper" in it })

        val twice = violations(others + workspace(detail = "BeamScreenTheme(BeamScreen.Detail) { BeamScreenTheme(BeamScreen.Detail) { DocumentDetailRoute() } }"))
        assertTrue(twice.toString(), twice.any { "Detail: 2 wrappers" in it })

        val sibling = violations(others + workspace(detail = "BeamScreenTheme(BeamScreen.Detail) { }\nDocumentDetailRoute(args = args)"))
        assertTrue(sibling.toString(), sibling.any { "Detail wrapper does not enclose DocumentDetailRoute" in it })

        val viewer = workspace().let { source(it.key, it.file.text.replace("PdfViewerRoute(id)", "BeamScreenTheme(BeamScreen.Detail) { DocumentDetailRoute() }")) }
        val wrongRoute = violations(others + viewer)
        assertTrue(wrongRoute.toString(), wrongRoute.any { "Detail wrapper outside the Routes.DOCUMENT_DETAIL destination" in it })

        val elsewhere = source("feature/x/src/main/java/E.kt", "package x\nfun E() { DocumentDetailRoute() }")
        assertTrue(violations(others + workspace() + elsewhere).any { "E.kt: DocumentDetailRoute outside the Detail wrapper" in it })

        val editor = source(
            "feature/x/src/main/java/F.kt",
            "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme\nfun F() { BeamScreenTheme(BeamScreen.FillSign) { } }"
        )
        assertTrue(violations(others + workspace() + editor).any { "FillSign: 1 wrappers, expected 0" in it })
    }

    @Test
    fun theGateFailsForAComputedScreen() {
        val computed = destinations(start = "val screen = BeamScreen.Start\nBeamScreenTheme(screen) { DocumentsRoute(entry = home) }")
        assertTrue(violations(listOf(computed, host(), shellTheme(), postScanTheme(), settingsTheme(), workspace())).any { "not a literal BeamScreen" in it })
    }

    @Test
    fun theGateFollowsAnAliasedWrapper() {
        val extra = source(
            "feature/x/src/main/java/Extra.kt",
            "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme as Themed\n" +
                "fun Extra() { Themed(BeamScreen.Start) { } }"
        )
        val problems = violations(listOf(destinations(), host(), extra, shellTheme(), postScanTheme(), settingsTheme(), workspace()))
        assertTrue(problems.toString(), problems.any { "Start: 2 wrappers" in it })
    }

    @Test
    fun theGateFailsForAMissingSearchWrapperAndAnUnregisteredScreen() {
        val bare = source(HOST, "package x\nfun Host() { SearchOverlay(visible = true) { } }")
        val problems = violations(listOf(destinations(), bare, shellTheme(), postScanTheme(), settingsTheme(), workspace()))
        assertTrue(problems.toString(), problems.any { "Search: 0 wrappers" in it })
        assertTrue(problems.toString(), problems.any { "SearchOverlay outside the Search wrapper" in it })

        val favorites = source(
            "feature/x/src/main/java/Favorites.kt",
            "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme\nfun F() { BeamScreenTheme(BeamScreen.Favorites) { } }"
        )
        assertTrue(violations(listOf(destinations(), host(), favorites, shellTheme(), postScanTheme(), settingsTheme(), workspace())).any { "Favorites: 1 wrappers" in it })
    }

    @Test
    fun shellThemeWrapsOnlyTheShellParts() {
        val files = ProductionSourceCorpus.files(listOf("main", "release", "debug")).map { file ->
            val key = file.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath
            Source(key, KotlinSourceAnalyzer.parse(key, file.readText()))
        }
        assertTrue("the scan covers' file is in the corpus", files.any { it.key == SCAN_COVERS })
        assertTrue("the lock gate's file is in the corpus", files.any { it.key == LOCK_GATE })
        assertEquals("ShellTheme call sites", emptyList<String>(), shellThemeViolations(files))
    }

    @Test
    fun theShellGateFailsForAShellThemeAroundTheScaffoldOrTheRail() {
        val around = source(
            SHELL_SLOT,
            "package x\nfun Slot() { ShellTheme { Scaffold { }; BulkActionBar() } }\n" +
                "fun Parts() { ShellTheme { ShellBand() }; ShellTheme { ShellNavigationLayer() } }"
        )
        val problems = shellThemeViolations(listOf(around, chrome()))
        assertTrue(problems.toString(), problems.any { "wraps Scaffold" in it })
        val rail = source(
            SHELL_SLOT,
            "package x\nfun S() { ShellTheme { ShellBand() }; ShellTheme { ShellNavigationLayer() }; " +
                "ShellTheme { BulkActionBar() }; ShellTheme { BulkActionRail() } }"
        )
        val railProblems = shellThemeViolations(listOf(rail, chrome()))
        assertTrue(railProblems.toString(), railProblems.any { "wraps BulkActionRail" in it })
        assertTrue(railProblems.toString(), railProblems.any { "4 ShellTheme wrappers in $SHELL_SLOT, expected 3" in it })
        val elsewhere = source("app/src/main/java/x/Other.kt", "package x\nfun O() { ShellTheme { ShellBand() } }")
        val moved = shellThemeViolations(listOf(slot(), chrome(), elsewhere))
        assertTrue(moved.toString(), moved.any { "ShellTheme outside the shell parts' files" in it })
        assertTrue(moved.toString(), moved.any { "ShellBand: 2 ShellTheme wrappers" in it })
        assertEquals(emptyList<String>(), shellThemeViolations(listOf(slot(), chrome())))
    }

    @Test
    fun theShellGateKeepsTheSelectionBarWrapperInTheSlot() {
        val bare = source(
            SHELL_SLOT,
            "package x\nfun S() { ShellTheme { ShellBand() }; ShellTheme { ShellNavigationLayer() }; BulkActionBar() }"
        )
        val missing = shellThemeViolations(listOf(bare, chrome()))
        assertTrue(missing.toString(), missing.any { "BulkActionBar: 0 ShellTheme wrappers" in it })
        val movedBar = source(
            SHELL_CHROME,
            "package x\nfun C() { ShellTheme { BeamSnackbarHost() }; ShellTheme { ShellScanFloatingAction() }; " +
                "ShellTheme { BulkActionBar() } }"
        )
        val moved = shellThemeViolations(listOf(bare, movedBar))
        assertTrue(moved.toString(), moved.any { "ShellTheme around BulkActionBar outside $SHELL_SLOT" in it })
    }

    @Test
    fun theScanCoversHaveOneShellThemeThatNeverHoldsTheCurtain() {
        assertEquals(emptyList<String>(), shellThemeViolations(listOf(slot(), chrome(), covers())))

        val curtainInside = covers(shell = "ScanCoverSurface { ReviewLikeHandoffSurface(preview) }")
        val inside = shellThemeViolations(listOf(slot(), chrome(), curtainInside))
        assertTrue(inside.toString(), inside.any { "ScanCoverSurface encloses the review handoff curtain" in it })

        val themedCurtain = covers(shell = "ShellTheme { PostScanReviewHandoffSurface(preview) }")
        val themed = shellThemeViolations(listOf(slot(), chrome(), themedCurtain))
        assertTrue(themed.toString(), themed.any { "ShellTheme wraps PostScanReviewHandoffSurface" in it })
        assertTrue(themed.toString(), themed.any { "2 ShellTheme wrappers in $SCAN_COVERS, expected 1" in it })
        assertTrue(themed.toString(), themed.any { "ShellTheme outside ScanCoverSurface" in it })

        val second = covers(exit = "ShellTheme { ScanCoverSurface() }")
        val twice = shellThemeViolations(listOf(slot(), chrome(), second))
        assertTrue(twice.toString(), twice.any { "2 ShellTheme wrappers in $SCAN_COVERS, expected 1" in it })

        val missing = shellThemeViolations(listOf(slot(), chrome(), source(SCAN_COVERS, "package x\nfun E() { Box() }")))
        assertTrue(missing.toString(), missing.any { "0 ShellTheme wrappers in $SCAN_COVERS, expected 1" in it })
    }

    @Test
    fun theLockGateHasOneShellThemeAroundItsOwnSurfaceOnly() {
        fun gate(body: String) = source(LOCK_GATE, "package x\nfun AppLockGate() { $body }")
        fun problems(body: String) = shellThemeViolations(listOf(slot(), chrome(), gate(body)))
        assertEquals(emptyList<String>(), problems("ShellTheme { LockGateSurface() }"))
        assertTrue(problems("LockGateSurface()").any { "0 ShellTheme wrappers in $LOCK_GATE, expected 1" in it })
        assertTrue(problems("ShellTheme { Box() }").any { "ShellTheme does not hold LockGateSurface alone" in it })
        val shared = problems("ShellTheme { LockGateSurface(); AppShellContent() }")
        assertTrue(shared.toString(), shared.any { "wraps AppShellContent" in it })
        assertTrue(shared.toString(), shared.any { "ShellTheme does not hold LockGateSurface alone" in it })
    }

    @Test
    fun postScanThemeWrapsItsThreeSurfacesInProduction() {
        val files = ProductionSourceCorpus.files(listOf("main", "release", "debug")).map { file ->
            val key = file.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath
            Source(key, KotlinSourceAnalyzer.parse(key, file.readText()))
        }
        assertTrue("PostScan's destinations are in the corpus", files.any { it.key == POSTSCAN_DESTINATIONS })
        assertEquals("PostScanTheme call sites", emptyList<String>(), postScanThemeViolations(files))
    }

    @Test
    fun thePostScanGateAcceptsTheShapeAndFailsEachMovedWrapper() {
        assertEquals(emptyList<String>(), postScanThemeViolations(listOf(postScanDestinations(), postScanCovers())))

        val removed = postScanDestinations(session = "PostScanReviewSessionRoute(sessionId)")
        val missing = postScanThemeViolations(listOf(removed, postScanCovers()))
        assertTrue(missing.toString(), missing.any { "Routes.POST_SCAN_REVIEW_SESSION: 0 PostScanTheme wrappers, expected 1" in it })
        assertTrue(missing.toString(), missing.any { "PostScanReviewSessionRoute outside a PostScanTheme" in it })
        assertTrue(missing.toString(), missing.any { "2 PostScanTheme wrappers, expected 3" in it })

        val extra = postScanDestinations(review = "PostScanTheme { PostScanTheme { PostScanReviewRoute(id) } }")
        val twice = postScanThemeViolations(listOf(extra, postScanCovers()))
        assertTrue(twice.toString(), twice.any { "Routes.POST_SCAN_REVIEW: 2 PostScanTheme wrappers, expected 1" in it })
        assertTrue(twice.toString(), twice.any { "4 PostScanTheme wrappers, expected 3" in it })
        val doubleCurtain = postScanCovers(curtain = "PostScanTheme { PostScanTheme { PostScanReviewHandoffSurface(preview) } }")
        val curtainTwice = postScanThemeViolations(listOf(postScanDestinations(), doubleCurtain))
        assertTrue(curtainTwice.toString(), curtainTwice.any { "$SCAN_COVERS: 2 PostScanTheme wrappers, expected 1" in it })

        val beside = postScanCovers(curtain = "PostScanTheme { }\nPostScanReviewHandoffSurface(preview)")
        val sibling = postScanThemeViolations(listOf(postScanDestinations(), beside))
        assertTrue(sibling.toString(), sibling.any { "PostScanTheme does not enclose PostScanReviewHandoffSurface" in it })
        assertTrue(sibling.toString(), sibling.any { "PostScanReviewHandoffSurface outside a PostScanTheme" in it })

        val elsewhere = source("feature/x/src/main/java/X.kt", "package x\nfun X() { PostScanTheme { PostScanReviewRoute(id) } }")
        val moved = postScanThemeViolations(listOf(postScanDestinations(), postScanCovers(), elsewhere))
        assertTrue(moved.toString(), moved.any { "PostScanTheme outside $POSTSCAN_DESTINATIONS and $SCAN_COVERS" in it })

        val screen = source(
            "feature/x/src/main/java/Y.kt",
            "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme\nfun Y() { BeamScreenTheme(BeamScreen.PostScan) { } }"
        )
        val second = violations(listOf(destinations(), host(), shellTheme(), postScanTheme(), settingsTheme(), workspace(), screen))
        assertTrue(second.toString(), second.any { "PostScan: 2 wrappers" in it })
        assertTrue(second.toString(), second.any { "PostScan wrapper outside $POSTSCAN_THEME" in it })
    }

    /**
     * `PostScanTheme` sits only in PostScan's destinations file and the scan covers' file: exactly one
     * inside each PostScan destination around that destination's route, exactly one in the covers'
     * file around the curtain, three in all; every route or curtain call in those files is inside one.
     */
    private fun postScanThemeViolations(files: List<Source>): List<String> {
        val problems = mutableListOf<String>()
        val wrappers = files.flatMap { source -> calls(source.file, setOf(POSTSCAN_THEME_NAME)).map { source.key to it } }
        wrappers.filter { (key, _) -> key != POSTSCAN_DESTINATIONS && key != SCAN_COVERS }
            .forEach { (key, _) -> problems += "$key: PostScanTheme outside $POSTSCAN_DESTINATIONS and $SCAN_COVERS" }
        if (wrappers.size != POSTSCAN_WRAPPERS) problems += "${wrappers.size} PostScanTheme wrappers, expected $POSTSCAN_WRAPPERS"
        val inDestinations = wrappers.filter { (key, _) -> key == POSTSCAN_DESTINATIONS }.map { it.second }
        POSTSCAN_ROUTES.forEach { (route, callee) ->
            val here = inDestinations.filter { routeOf(it) == route }
            if (here.size != 1) problems += "$route: ${here.size} PostScanTheme wrappers, expected 1"
            here.filterNot { encloses(it, callee) }.forEach { _ -> problems += "$route: PostScanTheme does not enclose $callee" }
        }
        inDestinations.filter { routeOf(it) !in POSTSCAN_ROUTES.keys }
            .forEach { _ -> problems += "$POSTSCAN_DESTINATIONS: PostScanTheme outside a PostScan destination" }
        val inCovers = wrappers.filter { (key, _) -> key == SCAN_COVERS }.map { it.second }
        if (files.any { it.key == SCAN_COVERS } && inCovers.size != 1) {
            problems += "$SCAN_COVERS: ${inCovers.size} PostScanTheme wrappers, expected 1"
        }
        inCovers.filterNot { encloses(it, POSTSCAN_CURTAIN) }
            .forEach { _ -> problems += "$SCAN_COVERS: PostScanTheme does not enclose $POSTSCAN_CURTAIN" }
        val pinned = mapOf(POSTSCAN_DESTINATIONS to POSTSCAN_ROUTES.values.toSet(), SCAN_COVERS to setOf(POSTSCAN_CURTAIN))
        files.filter { it.key in pinned }.forEach { source ->
            calls(source.file, pinned.getValue(source.key))
                .filterNot { callee -> wrappers.any { (key, call) -> key == source.key && insideLambdaOf(callee, call) } }
                .forEach { callee ->
                    problems += "${source.key}: ${(callee.calleeExpression as KtNameReferenceExpression).getReferencedName()} outside a PostScanTheme"
                }
        }
        return problems
    }

    @Test
    fun settingsThemeWrapsItsFourRoutesInProduction() {
        val files = ProductionSourceCorpus.files(listOf("main", "release", "debug")).map { file ->
            val key = file.relativeTo(ProductionSourceCorpus.rootDir).invariantSeparatorsPath
            Source(key, KotlinSourceAnalyzer.parse(key, file.readText()))
        }
        assertTrue("Settings' destinations are in the corpus", files.any { it.key == SHELL_DESTINATIONS })
        assertEquals("SettingsTheme call sites", emptyList<String>(), settingsThemeViolations(files))
    }

    @Test
    fun theSettingsGateAcceptsTheShapeAndFailsEachMovedWrapper() {
        assertEquals(emptyList<String>(), settingsThemeViolations(listOf(shellDestinations())))

        val removed = shellDestinations(privacy = "SettingsPrivacyRoute(onNavigateBack = back)")
        val missing = settingsThemeViolations(listOf(removed))
        assertTrue(missing.toString(), missing.any { "Routes.SETTINGS_PRIVACY: 0 SettingsTheme wrappers, expected 1" in it })
        assertTrue(missing.toString(), missing.any { "SettingsPrivacyRoute outside a SettingsTheme" in it })
        assertTrue(missing.toString(), missing.any { "3 SettingsTheme wrappers, expected 4" in it })

        val twice = settingsThemeViolations(
            listOf(shellDestinations(backup = "SettingsTheme { SettingsTheme { BackupSettingsRoute(onNavigateBack = back) } }"))
        )
        assertTrue(twice.toString(), twice.any { "Routes.SETTINGS_BACKUP: 2 SettingsTheme wrappers, expected 1" in it })
        assertTrue(twice.toString(), twice.any { "5 SettingsTheme wrappers, expected 4" in it })

        val beside = settingsThemeViolations(
            listOf(shellDestinations(backup = "SettingsTheme { }\nBackupSettingsRoute(onNavigateBack = back)"))
        )
        assertTrue(beside.toString(), beside.any { "Routes.SETTINGS_BACKUP: SettingsTheme does not enclose BackupSettingsRoute" in it })
        assertTrue(beside.toString(), beside.any { "BackupSettingsRoute outside a SettingsTheme" in it })

        val outsideTab = settingsThemeViolations(
            listOf(shellDestinations(root = "SettingsTheme { TopLevelDestination(padding) { SettingsRoute(chrome) } }"))
        )
        assertTrue(outsideTab.toString(), outsideTab.any { "Routes.SETTINGS: SettingsTheme sits outside TopLevelDestination" in it })

        val dialogOut = settingsThemeViolations(
            listOf(shellDestinations(signature = "SettingsTheme { SignatureSettingsRoute(back) }\nDrawSignatureDialog(onDismiss = d)"))
        )
        assertTrue(dialogOut.toString(), dialogOut.any { "DrawSignatureDialog outside a SettingsTheme" in it })

        val elsewhere = source("feature/x/src/main/java/X.kt", "package x\nfun X() { SettingsTheme { SettingsRoute(chrome) } }")
        val moved = settingsThemeViolations(listOf(shellDestinations(), elsewhere))
        assertTrue(moved.toString(), moved.any { "SettingsTheme outside $SHELL_DESTINATIONS" in it })

        val second = source(
            "feature/x/src/main/java/Y.kt",
            "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme\nfun Y() { BeamScreenTheme(BeamScreen.Settings) { } }"
        )
        val twoWrappers = violations(listOf(destinations(), host(), shellTheme(), postScanTheme(), settingsTheme(), workspace(), second))
        assertTrue(twoWrappers.toString(), twoWrappers.any { "Settings: 2 wrappers" in it })
        assertTrue(twoWrappers.toString(), twoWrappers.any { "Settings wrapper outside $SETTINGS_THEME" in it })
    }

    /**
     * `SettingsTheme` sits only in `ShellDestinations.kt`: exactly one inside each of the four Settings
     * destinations around that destination's route, four in all; the root one is inside
     * `TopLevelDestination`; every route call and `DrawSignatureDialog` in the file is inside one.
     * `settings/freeProInfo`, `welcome/value` and the paywall have none.
     */
    private fun settingsThemeViolations(files: List<Source>): List<String> {
        val problems = mutableListOf<String>()
        val wrappers = files.flatMap { source -> calls(source.file, setOf(SETTINGS_THEME_NAME)).map { source.key to it } }
        wrappers.filter { (key, _) -> key != SHELL_DESTINATIONS }
            .forEach { (key, _) -> problems += "$key: SettingsTheme outside $SHELL_DESTINATIONS" }
        if (wrappers.size != SETTINGS_ROUTES.size) problems += "${wrappers.size} SettingsTheme wrappers, expected ${SETTINGS_ROUTES.size}"
        val inDestinations = wrappers.filter { (key, _) -> key == SHELL_DESTINATIONS }.map { it.second }
        SETTINGS_ROUTES.forEach { (route, callee) ->
            val here = inDestinations.filter { routeOf(it) == route }
            if (here.size != 1) problems += "$route: ${here.size} SettingsTheme wrappers, expected 1"
            here.filterNot { encloses(it, callee) }.forEach { _ -> problems += "$route: SettingsTheme does not enclose $callee" }
        }
        inDestinations.filter { routeOf(it) !in SETTINGS_ROUTES.keys }
            .forEach { _ -> problems += "$SHELL_DESTINATIONS: SettingsTheme outside a Settings destination" }
        inDestinations.filter { routeOf(it) == SETTINGS_TAB_ROUTE }.forEach { wrapper ->
            val tab = calls(wrapper.containingFile, setOf("TopLevelDestination")).firstOrNull { insideLambdaOf(wrapper, it) }
            if (tab == null) problems += "$SETTINGS_TAB_ROUTE: SettingsTheme sits outside TopLevelDestination"
        }
        files.filter { it.key == SHELL_DESTINATIONS }.forEach { source ->
            calls(source.file, SETTINGS_ROUTES.values.toSet() + SETTINGS_DIALOG)
                .filterNot { callee -> inDestinations.any { insideLambdaOf(callee, it) } }
                .forEach { callee ->
                    problems += "${(callee.calleeExpression as KtNameReferenceExpression).getReferencedName()} outside a SettingsTheme"
                }
        }
        return problems
    }

    private fun settingsTheme(): Source = source(
        SETTINGS_THEME,
        "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme\n" +
            "fun SettingsTheme(content: () -> Unit) { BeamScreenTheme(BeamScreen.Settings, content) }"
    )

    /** Settings' destinations in the production shape: one `SettingsTheme` around each route. */
    private fun shellDestinations(
        root: String = "TopLevelDestination(padding) { SettingsTheme { SettingsRoute(chrome) } }",
        backup: String = "SettingsTheme { BackupSettingsRoute(onNavigateBack = back) }",
        signature: String = "SettingsTheme { SignatureSettingsRoute(back, drawingSurface = { d, c -> DrawSignatureDialog(d, c) }) }",
        privacy: String = "SettingsTheme { SettingsPrivacyRoute(onNavigateBack = back) }"
    ) = source(
        SHELL_DESTINATIONS,
        """
        package x
        fun NavGraphBuilder.settingsDestinations() {
            composable(route = Routes.SETTINGS) { $root }
            composable(route = Routes.SETTINGS_BACKUP) { $backup }
            composable(route = Routes.SETTINGS_SIGNATURE) { $signature }
            composable(route = Routes.SETTINGS_PRIVACY) { $privacy }
            composable(Routes.FREE_PRO_INFO) { WelcomeValueRoute(mode) }
        }
        """.trimIndent()
    )

    private fun postScanTheme(): Source = source(
        POSTSCAN_THEME,
        "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme\n" +
            "fun PostScanTheme(content: () -> Unit) { BeamScreenTheme(BeamScreen.PostScan, content) }"
    )

    /** PostScan's destinations in the production shape: one `PostScanTheme` around each route. */
    private fun postScanDestinations(
        review: String = "PostScanTheme { PostScanReviewRoute(id) }",
        session: String = "PostScanTheme { PostScanReviewSessionRoute(sessionId) }"
    ) = source(
        POSTSCAN_DESTINATIONS,
        """
        package x
        fun NavGraphBuilder.postScanDestinations() {
            composable(route = Routes.POST_SCAN_REVIEW) { entry ->
                val id = entry.id
                $review
            }
            composable(route = Routes.POST_SCAN_REVIEW_SESSION) { entry ->
                $session
            }
        }
        """.trimIndent()
    )

    /** The covers' file with the curtain in its `PostScanTheme` and the shell's one `ShellTheme`. */
    private fun postScanCovers(curtain: String = "PostScanTheme { PostScanReviewHandoffSurface(preview) }") = source(
        SCAN_COVERS,
        "package x\nfun ReviewLikeHandoffSurface() { $curtain }\nfun ScanCoverSurface() { ShellTheme { Box() } }"
    )

    /** The covers' file in the production shape: one `ShellTheme`, in `ScanCoverSurface`, called by the four covers. */
    private fun covers(
        shell: String = "ScanCoverSurface { CenteredScanFlowMessage(message) }",
        exit: String = "ScanCoverSurface()"
    ) = source(
        SCAN_COVERS,
        """
        package x
        fun ScanFlowShell() { Box(Modifier.clickable { }) { ReviewLikeHandoffSurface(preview); $shell } }
        fun ScanCoverSurface(content: () -> Unit) { ShellTheme { Box(content = content) } }
        fun ExternalCaptureCover() { ScanCoverSurface() }
        fun PostScanExitCover() { $exit }
        fun PreparingReviewOverlay() { ScanCoverSurface(Modifier.clickable { }) { CenteredScanFlowMessage(message) } }
        """.trimIndent()
    )

    private fun slot() = source(
        SHELL_SLOT,
        "package x\nfun S() { ShellTheme { ShellBand() }; ShellTheme { ShellNavigationLayer() }; ShellTheme { BulkActionBar() } }"
    )

    private fun chrome() = source(
        SHELL_CHROME,
        "package x\nfun C() { ShellTheme { BeamSnackbarHost() }; ShellTheme { ShellScanFloatingAction() } }"
    )

    /**
     * `ShellTheme` sits only in the shell's slot and chrome files, each call around one shell part
     * (the band, the tabs' layer, the selection bar, Scan, the snackbar host) and around none of the
     * content, the scaffold or the rail and its selection actions; each part has exactly one. The
     * slot holds exactly three (band, tabs' layer, selection bar; slice 2.3b), and the selection
     * bar's is in the slot. Since slice 2.3c the scan covers' file holds exactly one, the body of
     * `ScanCoverSurface`, which wraps no shell part; no `ShellTheme` and no `ScanCoverSurface` call
     * encloses the review handoff curtain, which keeps PostScan's design. Since Options in B C1 the
     * lock gate's file holds exactly one, in `AppLockGate`, around `LockGateSurface` and nothing else.
     */
    private fun shellThemeViolations(files: List<Source>): List<String> {
        val problems = mutableListOf<String>()
        val wrappers = files.flatMap { source -> calls(source.file, setOf(SHELL_THEME_NAME)).map { source.key to it } }
        wrappers.forEach { (key, call) ->
            if (key != SHELL_SLOT && key != SHELL_CHROME && key != SHELL_THEME &&
                key != SCAN_COVERS && key != LOCK_GATE
            ) {
                problems += "$key: ShellTheme outside the shell parts' files"
            }
            (SHELL_FORBIDDEN + CURTAIN).filter { encloses(call, it) }.forEach { problems += "$key: ShellTheme wraps $it" }
            if (key == SCAN_COVERS) {
                val owner = PsiTreeUtil.getParentOfType(call, KtNamedFunction::class.java)?.name
                if (owner != SCAN_COVER_SURFACE) problems += "$key: ShellTheme outside $SCAN_COVER_SURFACE"
            } else if (key == LOCK_GATE) {
                val owner = PsiTreeUtil.getParentOfType(call, KtNamedFunction::class.java)?.name
                val held = call.lambdaArguments.singleOrNull()?.getLambdaExpression()?.bodyExpression?.statements.orEmpty()
                    .map { (it as? KtCallExpression)?.calleeExpression?.text }
                if (owner != "AppLockGate" || held != listOf(LOCK_GATE_SURFACE)) {
                    problems += "$key: ShellTheme does not hold $LOCK_GATE_SURFACE alone"
                }
            } else if (SHELL_PARTS.none { encloses(call, it) }) {
                problems += "$key: ShellTheme wraps no shell part"
            }
        }
        files.forEach { source ->
            calls(source.file, setOf(SCAN_COVER_SURFACE)).filter { call -> CURTAIN.any { encloses(call, it) } }
                .forEach { _ -> problems += "${source.key}: $SCAN_COVER_SURFACE encloses the review handoff curtain" }
        }
        val inCovers = wrappers.count { (key, _) -> key == SCAN_COVERS }
        if (files.any { it.key == SCAN_COVERS } && inCovers != 1) {
            problems += "$inCovers ShellTheme wrappers in $SCAN_COVERS, expected 1"
        }
        val inGate = wrappers.count { (key, _) -> key == LOCK_GATE }
        if (files.any { it.key == LOCK_GATE } && inGate != 1) {
            problems += "$inGate ShellTheme wrappers in $LOCK_GATE, expected 1"
        }
        SHELL_PARTS.forEach { part ->
            val count = wrappers.count { (_, call) -> encloses(call, part) }
            if (count != 1) problems += "$part: $count ShellTheme wrappers, expected 1"
        }
        wrappers.filter { (key, call) -> key != SHELL_SLOT && encloses(call, SELECTION_BAR) }
            .forEach { (key, _) -> problems += "$key: ShellTheme around $SELECTION_BAR outside $SHELL_SLOT" }
        val inSlot = wrappers.count { (key, _) -> key == SHELL_SLOT }
        if (inSlot != SLOT_WRAPPERS) problems += "$inSlot ShellTheme wrappers in $SHELL_SLOT, expected $SLOT_WRAPPERS"
        return problems
    }

    private class Source(val key: String, val file: KtFile)

    private fun source(key: String, text: String) = Source(key, KotlinSourceAnalyzer.parse(key, text))

    private fun shellTheme(): Source = source(
        SHELL_THEME,
        "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme\n" +
            "fun ShellTheme(content: () -> Unit) { BeamScreenTheme(BeamScreen.Shell, content) }"
    )

    private fun violations(files: List<Source>): List<String> {
        val problems = mutableListOf<String>()
        val wrappers = files.flatMap { wrappersIn(it, problems) }
        val byScreen = wrappers.groupBy { it.screen }
        BeamScreen.entries.forEach { screen ->
            val count = byScreen[screen.name].orEmpty().size
            val expected = if (screen in WRAPPED) 1 else 0
            if (count != expected) problems += "${screen.name}: $count wrappers, expected $expected"
        }
        DESTINATION_SCREENS.forEach { (screen, route) ->
            byScreen[screen.name].orEmpty().forEach { wrapper ->
                if (wrapper.key != DESTINATIONS || routeOf(wrapper.call) != route) {
                    problems += "${wrapper.key}: ${screen.name} wrapper outside the $route destination"
                }
                val content = DESTINATION_CONTENT[screen] ?: START_CONTENT
                if (!encloses(wrapper.call, content)) {
                    problems += "${wrapper.key}: ${screen.name} wrapper does not enclose $content"
                }
            }
        }
        byScreen[BeamScreen.Shell.name].orEmpty().forEach { wrapper ->
            if (wrapper.key != SHELL_THEME) problems += "${wrapper.key}: Shell wrapper outside $SHELL_THEME"
        }
        byScreen[BeamScreen.PostScan.name].orEmpty().forEach { wrapper ->
            if (wrapper.key != POSTSCAN_THEME) problems += "${wrapper.key}: PostScan wrapper outside $POSTSCAN_THEME"
        }
        byScreen[BeamScreen.Settings.name].orEmpty().forEach { wrapper ->
            if (wrapper.key != SETTINGS_THEME) problems += "${wrapper.key}: Settings wrapper outside $SETTINGS_THEME"
        }
        byScreen[BeamScreen.Detail.name].orEmpty().forEach { wrapper ->
            if (wrapper.key != WORKSPACE || routeOf(wrapper.call) != DETAIL_ROUTE) {
                problems += "${wrapper.key}: Detail wrapper outside the $DETAIL_ROUTE destination"
            }
            if (!encloses(wrapper.call, DETAIL_CONTENT)) problems += "${wrapper.key}: Detail wrapper does not enclose $DETAIL_CONTENT"
        }
        files.forEach { source ->
            calls(source.file, setOf(DETAIL_CONTENT))
                .filterNot { content -> wrappers.any { it.screen == BeamScreen.Detail.name && insideLambdaOf(content, it.call) } }
                .forEach { _ -> problems += "${source.key}: $DETAIL_CONTENT outside the Detail wrapper" }
        }
        byScreen[BeamScreen.Search.name].orEmpty().forEach { wrapper ->
            if (wrapper.key != HOST) problems += "${wrapper.key}: Search wrapper outside $HOST"
            if (!encloses(wrapper.call, SEARCH_CONTENT)) problems += "${wrapper.key}: Search wrapper does not enclose $SEARCH_CONTENT"
        }
        files.firstOrNull { it.key == DESTINATIONS }?.let { source ->
            calls(source.file, setOf(START_CONTENT)).forEach { content ->
                val screen = DESTINATION_SCREENS.entries.firstOrNull { it.value == routeOf(content) }?.key
                val wrapped = wrappers.any { it.screen == screen?.name && insideLambdaOf(content, it.call) }
                if (!wrapped) problems += "$DESTINATIONS: $START_CONTENT outside the ${screen?.name ?: "destination"} wrapper"
            }
        }
        files.firstOrNull { it.key == DESTINATIONS }?.let { source ->
            val route = DESTINATION_SCREENS.getValue(BeamScreen.Reminders)
            calls(source.file, setOf(REMINDERS_CONTENT)).forEach { content ->
                val wrapped = wrappers.any { it.screen == BeamScreen.Reminders.name && insideLambdaOf(content, it.call) }
                if (!wrapped) problems += "$DESTINATIONS: $REMINDERS_CONTENT outside the Reminders wrapper"
                if (routeOf(content) != route) problems += "$DESTINATIONS: $REMINDERS_CONTENT outside the $route destination"
            }
        }
        files.filter { it.key != DESTINATIONS }.forEach { source ->
            if (calls(source.file, setOf(REMINDERS_CONTENT)).isNotEmpty()) {
                problems += "${source.key}: $REMINDERS_CONTENT outside $DESTINATIONS"
            }
        }
        files.firstOrNull { it.key == HOST }?.let { source ->
            calls(source.file, setOf(SEARCH_CONTENT))
                .filterNot { overlay -> wrappers.any { it.screen == BeamScreen.Search.name && insideLambdaOf(overlay, it.call) } }
                .forEach { _ -> problems += "$HOST: $SEARCH_CONTENT outside the Search wrapper" }
        }
        return problems
    }

    private class Wrapper(val key: String, val screen: String?, val call: KtCallExpression)

    private fun wrappersIn(source: Source, problems: MutableList<String>): List<Wrapper> {
        val key = source.key
        val file = source.file
        val themeNames = namesOf(file, "$THEME.$WRAPPER", WRAPPER)
        val screenNames = namesOf(file, "$THEME.BeamScreen", "BeamScreen")
        PsiTreeUtil.findChildrenOfType(file, KtCallableReferenceExpression::class.java)
            .filter { it.callableReference.getReferencedName() in themeNames }
            .forEach { _ -> problems += "$key: $WRAPPER used as a function reference" }
        return calls(file, themeNames).map { call ->
            val screen = screenLiteral(call, screenNames)
            if (screen == null) problems += "$key: $WRAPPER argument is not a literal BeamScreen value"
            Wrapper(key, screen, call)
        }
    }

    /** The simple name plus every import alias of [fqName] in [file]. */
    private fun namesOf(file: KtFile, fqName: String, simple: String): Set<String> =
        setOf(simple) + file.importDirectives.filter { it.importedFqName?.asString() == fqName }.mapNotNull { it.aliasName }

    private fun calls(root: PsiElement, names: Set<String>): List<KtCallExpression> =
        PsiTreeUtil.findChildrenOfType(root, KtCallExpression::class.java)
            .filter { (it.calleeExpression as? KtNameReferenceExpression)?.getReferencedName() in names }

    private fun screenLiteral(call: KtCallExpression, screenNames: Set<String>): String? {
        val argument = call.valueArguments.firstOrNull { it.getArgumentName()?.asName?.asString() == "screen" }
            ?: call.valueArguments.firstOrNull { !it.isNamed() && it.getArgumentExpression() !is KtLambdaExpression }
        val expression = argument?.getArgumentExpression() as? KtDotQualifiedExpression ?: return null
        val receiver = (expression.receiverExpression as? KtNameReferenceExpression)?.getReferencedName()
        val value = (expression.selectorExpression as? KtNameReferenceExpression)?.getReferencedName()
        return value.takeIf { receiver in screenNames && BeamScreen.entries.any { it.name == value } }
    }

    private fun lambdasOf(call: KtCallExpression): List<KtLambdaExpression> =
        call.valueArguments.mapNotNull { it.getArgumentExpression() as? KtLambdaExpression }

    private fun encloses(call: KtCallExpression, name: String): Boolean =
        lambdasOf(call).any { lambda -> calls(lambda, setOf(name)).isNotEmpty() }

    private fun insideLambdaOf(element: PsiElement, call: KtCallExpression): Boolean =
        lambdasOf(call).any { PsiTreeUtil.isAncestor(it, element, true) }

    /** The route text (as written, for example `Routes.DOCUMENTS`) of the nearest enclosing `composable(...)` call with [element] in its lambda, or null. */
    private fun routeOf(element: PsiElement): String? {
        var parent = PsiTreeUtil.getParentOfType(element, KtCallExpression::class.java, true)
        while (parent != null) {
            if ((parent.calleeExpression as? KtNameReferenceExpression)?.getReferencedName() == "composable") {
                val route = parent.valueArguments.firstOrNull { it.getArgumentName()?.asName?.asString() == "route" }
                    ?: parent.valueArguments.firstOrNull()
                val routeText = route?.getArgumentExpression()?.text?.filterNot(Char::isWhitespace)
                return if (insideLambdaOf(element, parent)) routeText else null
            }
            parent = PsiTreeUtil.getParentOfType(parent, KtCallExpression::class.java, true)
        }
        return null
    }

    private fun destinations(
        reminders: String = "BeamScreenTheme(BeamScreen.Reminders) { DocumentRemindersRoute(snackbarHostState = host) }",
        imports: String = "import $THEME.BeamScreen\nimport $THEME.BeamScreenTheme",
        start: String = "BeamScreenTheme(BeamScreen.Start) { DocumentsRoute(entry = home) }",
        list: String = "BeamScreenTheme(BeamScreen.DocumentList) { DocumentsRoute(entry = list) }",
        folders: String = "BeamScreenTheme(BeamScreen.Folders) { DocumentsRoute(entry = folders) }"
    ): Source = source(
        DESTINATIONS,
        """
        package com.rafaelpaula.beamdocs.navigation
        $imports
        fun NavGraphBuilder.documentListDestinations() {
            composable(route = Routes.DOCUMENTS, enterTransition = { enter() }) { entry ->
                TopLevelDestination(padding) {
                    $start
                }
            }
            composable(route = Routes.DOCUMENT_LIST) { entry ->
                TopLevelDestination(padding) {
                    $list
                }
            }
            composable(route = Routes.FOLDERS) { entry ->
                TopLevelDestination(padding) {
                    $folders
                }
            }
            composable(route = Routes.DUE_DATES) { entry ->
                TopLevelDestination(padding) {
                    $reminders
                }
            }
        }
        """.trimIndent()
    )

    private fun workspace(
        detail: String = "BeamScreenTheme(BeamScreen.Detail) { DocumentDetailRoute(args = args) }"
    ): Source = source(
        WORKSPACE,
        """
        package com.rafaelpaula.beamdocs.navigation
        import $THEME.BeamScreen
        import $THEME.BeamScreenTheme
        fun NavGraphBuilder.documentWorkspaceDestinations() {
            composable(route = Routes.DOCUMENT_DETAIL) { entry ->
                DocumentDetailListBackHandler(previousRoute) { }
                $detail
            }
            composable(route = Routes.PDF_VIEWER) { entry -> PdfViewerRoute(id) }
        }
        """.trimIndent()
    )

    private fun host(): Source = source(
        HOST,
        "package x\nimport $THEME.BeamScreen\nimport $THEME.BeamScreenTheme\n" +
            "fun Host() {\n    report()\n    BeamScreenTheme(BeamScreen.Search) { SearchOverlay(visible = true) { } }\n}"
    )

    private companion object {
        const val THEME = "com.rafaelpaula.beamdocs.core.ui.theme"
        const val WRAPPER = "BeamScreenTheme"
        const val START_CONTENT = "DocumentsRoute"
        const val SEARCH_CONTENT = "SearchOverlay"
        const val REMINDERS_CONTENT = "DocumentRemindersRoute"
        const val DETAIL_CONTENT = "DocumentDetailRoute"
        const val DETAIL_ROUTE = "Routes.DOCUMENT_DETAIL"
        const val WORKSPACE = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/DocumentWorkspaceDestinations.kt"
        const val DESTINATIONS = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/DocumentListDestinations.kt"
        const val HOST =
            "feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsSearchOverlayHost.kt"

        /** The screens with a wrapper today: one each. Every other value has none until its slice. */
        val WRAPPED = setOf(
            BeamScreen.Start, BeamScreen.Folders, BeamScreen.DocumentList, BeamScreen.Reminders, BeamScreen.Search,
            BeamScreen.Shell, BeamScreen.PostScan, BeamScreen.Detail, BeamScreen.Settings
        )

        /** The destination screens of `DocumentListDestinations.kt` and the route each one's wrapper sits in. */
        val DESTINATION_SCREENS = mapOf(
            BeamScreen.Start to "Routes.DOCUMENTS",
            BeamScreen.Folders to "Routes.FOLDERS",
            BeamScreen.DocumentList to "Routes.DOCUMENT_LIST",
            BeamScreen.Reminders to "Routes.DUE_DATES"
        )

        /** The route composable each destination wrapper encloses; Start, Folders and DocumentList share one. */
        val DESTINATION_CONTENT = mapOf(BeamScreen.Reminders to "DocumentRemindersRoute")
        const val SHELL_THEME = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/ShellTheme.kt"
        const val SHELL_SLOT = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/BottomShellSlot.kt"
        const val SHELL_CHROME = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppShellChrome.kt"
        const val SHELL_THEME_NAME = "ShellTheme"
        const val SELECTION_BAR = "BulkActionBar"
        const val SLOT_WRAPPERS = 3
        const val SCAN_COVERS = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/ScanFlowCovers.kt"
        const val SCAN_COVER_SURFACE = "ScanCoverSurface"
        const val LOCK_GATE = "app/src/main/java/com/rafaelpaula/beamdocs/applock/AppLockGate.kt"
        const val LOCK_GATE_SURFACE = "LockGateSurface"
        const val POSTSCAN_THEME = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/PostScanTheme.kt"
        const val POSTSCAN_DESTINATIONS = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/PostScanDestinations.kt"
        const val POSTSCAN_THEME_NAME = "PostScanTheme"
        const val POSTSCAN_CURTAIN = "PostScanReviewHandoffSurface"
        const val POSTSCAN_WRAPPERS = 3
        val POSTSCAN_ROUTES = mapOf(
            "Routes.POST_SCAN_REVIEW" to "PostScanReviewRoute",
            "Routes.POST_SCAN_REVIEW_SESSION" to "PostScanReviewSessionRoute"
        )
        const val SETTINGS_THEME = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/SettingsTheme.kt"
        const val SHELL_DESTINATIONS = "app/src/main/java/com/rafaelpaula/beamdocs/navigation/ShellDestinations.kt"
        const val SETTINGS_THEME_NAME = "SettingsTheme"
        const val SETTINGS_TAB_ROUTE = "Routes.SETTINGS"
        const val SETTINGS_DIALOG = "DrawSignatureDialog"
        val SETTINGS_ROUTES = mapOf(
            "Routes.SETTINGS" to "SettingsRoute",
            "Routes.SETTINGS_BACKUP" to "BackupSettingsRoute",
            "Routes.SETTINGS_SIGNATURE" to "SignatureSettingsRoute",
            "Routes.SETTINGS_PRIVACY" to "SettingsPrivacyRoute"
        )
        val CURTAIN = listOf("ReviewLikeHandoffSurface", "PostScanReviewHandoffSurface")
        val SHELL_PARTS = listOf("ShellBand", "ShellNavigationLayer", SELECTION_BAR, "ShellScanFloatingAction", "BeamSnackbarHost")
        val SHELL_FORBIDDEN = listOf(
            "Scaffold", "BeamDocsAppNavHost", "NavHost", "AppShellContent", "TopLevelDestination",
            "ShellRailFrame", "ShellNavigationRail", "AppShellRail", "BulkActionRail"
        )
    }
}
