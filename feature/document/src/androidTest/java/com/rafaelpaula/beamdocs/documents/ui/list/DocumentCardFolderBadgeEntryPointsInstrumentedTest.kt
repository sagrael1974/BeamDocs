package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.intl.LocaleList
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DOCUMENT_FOLDER_BADGE_TAG
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.FolderTonePixels
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B3a1, A5: whether a card draws the folder badge depends on the kind of list, hosted on the
 * production route (the real `DocumentsViewModel` over the fakes, `StartReturnScene`) in a test
 * `NavHost` of this class's own with Start, the Dokumenty tab and the nested `Bez folderu` list.
 *
 * - An unfiled document has the neutral badge on `Wszystkie` with the `Bez folderu` chip active and no
 *   badge on the nested `Bez folderu` route.
 * - A document of a custom folder has the badge on Start and on `Wszystkie`, and none in its folder's
 *   drill-down.
 *
 * Absence is asserted on the badge's test tag, never on the folder name as text: the filed document
 * is titled like its folder, and its title stays in semantics. Polish, light, synthetic documents.
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardFolderBadgeEntryPointsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene by lazy { StartReturnScene(composeRule) }
    private lateinit var nav: NavHostController
    private var neutralContainer = Color.Unspecified

    @After
    fun tearDown() {
        scene.tearDown()
    }

    @Test
    fun anUnfiledDocumentHasTheNeutralBadgeOnWszystkieWithTheChipAndNoneOnTheNestedUnfiledList() {
        launch()
        open(FOLDERS)
        composeRule.onNodeWithTag(DocumentListTestTags.chip(DocumentsChip.Unfiled.name), useUnmergedTree = true).performClick()
        scene.settle()
        assertEquals("Wszystkie + Bez folderu: unfiled badges", 1, badgesIn(listCard(UNFILED_ID)))
        assertEquals(
            "Wszystkie + Bez folderu: the badge names 'Bez folderu'",
            1,
            scene.count(hasText(UNFILED_NAME) and hasAnyAncestor(hasTestTag(DOCUMENT_FOLDER_BADGE_TAG)) and hasAnyAncestor(listCard(UNFILED_ID)))
        )
        val badge = composeRule.onNode(
            hasTestTag(DOCUMENT_FOLDER_BADGE_TAG) and hasAnyAncestor(listCard(UNFILED_ID)),
            useUnmergedTree = true
        ).fetchSemanticsNode().boundsInRoot
        val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val density = composeRule.density.density
        FolderTonePixels.assertPixel("neutral badge fill", neutralContainer, image, badge.left + 4f * density, badge.center.y)

        open(UNFILED_LIST)
        assertEquals("nested Bez folderu: the card is listed", 1, scene.count(listCard(UNFILED_ID)))
        assertEquals("nested Bez folderu: unfiled badges", 0, badgesIn(listCard(UNFILED_ID)))
        assertEquals(
            "nested Bez folderu: the title stays in semantics",
            1,
            scene.count(hasText(UNFILED_TITLE) and hasAnyAncestor(listCard(UNFILED_ID)))
        )
    }

    @Test
    fun aFiledDocumentHasTheBadgeOnStartAndWszystkieAndNoneInItsFoldersDrillDown() {
        launch()
        // Start: both recent cards name their folder; one badge reads the folder's name.
        assertEquals("Start: badges on the recent cards", 2, badgesIn(hasTestTag(DocumentListTestTags.HomeRecentCard)))
        assertEquals(
            "Start: the filed card's badge",
            1,
            scene.count(
                hasText(FOLDER_NAME) and hasAnyAncestor(hasTestTag(DOCUMENT_FOLDER_BADGE_TAG)) and
                    hasAnyAncestor(hasTestTag(DocumentListTestTags.HomeRecentCard))
            )
        )

        open(FOLDERS)
        assertEquals("Wszystkie: filed badges", 1, badgesIn(listCard(FILED_ID)))
        assertEquals(
            "Wszystkie: the badge names the folder",
            1,
            scene.count(hasText(FOLDER_NAME) and hasAnyAncestor(hasTestTag(DOCUMENT_FOLDER_BADGE_TAG)) and hasAnyAncestor(listCard(FILED_ID)))
        )

        composeRule.runOnUiThread { scene.viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(FOLDER_ID, FOLDER_NAME))) }
        scene.settle()
        assertEquals("drill-down: the card is listed", 1, scene.count(listCard(FILED_ID)))
        assertEquals("drill-down: filed badges", 0, badgesIn(listCard(FILED_ID)))
        // The title, which equals the folder name, is still the card's text.
        assertEquals(
            "drill-down: the title stays in semantics",
            1,
            scene.count(hasText(FOLDER_NAME) and hasAnyAncestor(listCard(FILED_ID)))
        )
    }

    // ---- host -----------------------------------------------------------------------------------

    private fun launch() {
        scene.start(
            items = ITEMS,
            folders = FakeFoldersRepository(MutableStateFlow(FOLDERS_SEED)),
            recent = StartReturnScene.RecentRead.Documents(ITEMS)
        ) { Host() }
        scene.settle()
    }

    private fun open(route: String) {
        composeRule.runOnUiThread { nav.navigate(route) }
        composeRule.waitForIdle()
        scene.settle()
    }

    @Composable
    private fun Host() {
        DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("pl-PL"))) {
            val navController = rememberNavController()
            nav = navController
            NavHost(navController = navController, startDestination = START) {
                route(START, startEntry, BeamScreen.Start, navController)
                route(FOLDERS, DocumentsRouteEntry(DocumentsTopLevelMode.Folders), BeamScreen.Folders, navController)
                route(
                    UNFILED_LIST,
                    DocumentsRouteEntry(DocumentsTopLevelMode.Home, documentListFilter = DocumentListFilter.UNASSIGNED),
                    BeamScreen.DocumentList,
                    navController
                )
            }
        }
    }

    private fun NavGraphBuilder.route(name: String, entry: DocumentsRouteEntry, screen: BeamScreen, navController: NavHostController) {
        composable(name) { backStackEntry ->
            BeamScreenTheme(screen) {
                val neutral = BeamFolderTone.Neutral.container
                SideEffect { neutralContainer = neutral }
                scene.NavHostRoute(entry, navController, backStackEntry)
            }
        }
    }

    private fun listCard(id: Long): SemanticsMatcher = hasTestTag(DocumentListTestTags.card(id))

    private fun badgesIn(card: SemanticsMatcher): Int =
        scene.count(hasTestTag(DOCUMENT_FOLDER_BADGE_TAG) and hasAnyAncestor(card))

    private companion object {
        const val START = "start"
        const val FOLDERS = "folders"
        const val UNFILED_LIST = "documents/unassigned"
        const val FOLDER_ID = 2L
        const val FOLDER_NAME = "Finanse"
        const val UNFILED_ID = 1L
        const val FILED_ID = 2L
        const val UNFILED_TITLE = "Paragon sklepowy"
        const val UNFILED_NAME = "Bez folderu"
        val FOLDERS_SEED = listOf(FolderItem(1L, "Dom", 1L), FolderItem(FOLDER_ID, FOLDER_NAME, 2L))

        /** The filed document is titled like its folder, so absence can only be read from the tag. */
        val ITEMS = listOf(
            DocumentItem(
                id = FILED_ID,
                fileName = "$FOLDER_NAME.pdf",
                thumbnailUri = null,
                createdAt = DocumentCardBFixtures.BASE_MILLIS,
                pageCount = 2,
                folderId = FOLDER_ID,
                ocrStatus = OcrStatus.DONE
            ),
            DocumentItem(
                id = UNFILED_ID,
                fileName = "$UNFILED_TITLE.pdf",
                thumbnailUri = null,
                createdAt = DocumentCardBFixtures.BASE_MILLIS - 60_000L,
                pageCount = 1,
                folderId = null,
                ocrStatus = OcrStatus.DONE
            )
        )
    }
}
