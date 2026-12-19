package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.espresso.Espresso
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchStateHolder
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.lang.reflect.Proxy
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Assert.assertEquals

/**
 * The Dokumenty tab hosted as the app hosts it, for the folder hub and folder interior tests
 * (S3-B3b B3-B6, B12-B15; S3-B3c reuses it): a `NavHost` with the Foldery tab, the nested document
 * list destination (`list/{filter}`, as `DocumentListDestinations` registers it) and a Detail
 * cover, and on request a Start destination first; each destination composes the production route pieces in [DocumentsRoute]'s order — the
 * route action handler, the event announcer and the route dialogs included — over the real
 * [DocumentsViewModel] and a [FolderLibraryFake]. Only Hilt is replaced: the ViewModel and
 * Search's state holder are built over the fakes, and the share manager is built over stores that fail on use.
 * One shared snackbar host stands for the shell's. Synthetic names only; nothing is logged.
 */
internal class DocumentsHostedRouteScene(private val composeRule: StartReturnRule) {
    val scheduler = TestCoroutineScheduler()
    lateinit var library: FolderLibraryFake
        private set
    lateinit var viewModel: DocumentsViewModel
        private set
    lateinit var nav: NavHostController
        private set
    var folderSearchHolder: FolderHubSearchStateHolder? = null
        private set
    val snackbar = SnackbarHostState()

    /** The shell's Dokumenty tab reselect counter. */
    val reselectionVersion = mutableIntStateOf(0)

    /** Every snackbar message the shared host showed, in order, however briefly. */
    val shownMessages = mutableListOf<String>()

    /** The host's first destination: Dokumenty, or Start when [start] is asked for it. */
    private var startDestination = FOLDERS

    /** Every route the nested list destination was asked to open, in order. */
    val openedLists = mutableListOf<DocumentListFilter>()

    /** The route's import (`DocumentsAction.ImportPdfClick`): how often it ran, and whether it is offered enabled. */
    var importClicks = 0
        private set
    var importEnabled = true

    /** The selection chrome the shell would draw (count, Close, `Przenieś`, ...), or null. */
    var selectionChrome: DocumentSelectionChrome? = null
        private set

    /**
     * [wrap] puts the theme (and any forced configuration) around the host; the app theme by default.
     * With [restoration] the host is set through it, so a test can emulate a saved-instance-state
     * recreation of the whole content ([StateRestorationTester.emulateSavedInstanceStateRestore]).
     * With [startOnHome] the host opens on a Start destination (szukaj-b P3-AC3) instead of Foldery.
     */
    fun start(
        folders: List<FolderItem>,
        documents: List<DocumentItem>,
        folderSearch: Boolean = false,
        startOnHome: Boolean = false,
        prepare: (FolderLibraryFake) -> Unit = {},
        restoration: StateRestorationTester? = null,
        wrap: @Composable (@Composable () -> Unit) -> Unit = { content -> ScannerAppTheme { content() } }
    ) {
        library = FolderLibraryFake(folders, documents).also(prepare)
        startDestination = if (startOnHome) START else FOLDERS
        composeRule.runOnUiThread {
            val dispatcher = StandardTestDispatcher(scheduler)
            viewModel = createDocumentsViewModel(
                dispatcher = dispatcher,
                repository = library.documents,
                foldersRepository = library
            )
            if (folderSearch) {
                folderSearchHolder = FolderHubSearchStateHolder(
                    savedStateHandle = SavedStateHandle(),
                    foldersRepository = library,
                    documentsRepository = library.documents,
                    stringResourceProvider = FakeStringResourceProvider(),
                    dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher),
                    dateContextSource = DocumentListDateContextSource(
                        systemTimeChanges = { emptyFlow() },
                        clock = Clock.fixed(Instant.parse("2026-09-15T10:00:00Z"), ZoneOffset.UTC)
                    )
                )
            }
        }
        if (restoration != null) {
            restoration.setContent { wrap { Host() } }
        } else {
            composeRule.setContent { wrap { Host() } }
        }
        settle()
    }

    fun tearDown() {
        if (::viewModel.isInitialized) composeRule.runOnUiThread { viewModel.viewModelScope.cancel() }
    }

    /** Runs the streams' held work and lets the main thread deliver it, a few rounds deep. */
    fun settle() {
        repeat(StartReturnScene.SETTLE_ROUNDS) {
            scheduler.advanceTimeBy(StartReturnScene.SETTLE_STEP_MILLIS)
            scheduler.runCurrent()
            composeRule.waitForIdle()
        }
    }

    /** Opens a nested list the way the list link does: the list route of [filter]. */
    fun openList(filter: DocumentListFilter) {
        composeRule.runOnUiThread { nav.navigate("list/${filter.routeKey}") }
        settle()
    }

    /** Back as the system sends it: through the activity's back dispatcher. */
    fun back() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    /**
     * Back as the system sends it, without running the streams' held work: the query it clears has
     * not passed the debounce yet, so the result drawn before the Back is still the presented one.
     * Only the main thread is let idle.
     */
    fun backHoldingStream() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    /** Back to the focused window, so an open bottom sheet or dialog is dismissed, not the activity. */
    fun dismissSheet() {
        Espresso.pressBack()
        settle()
    }

    /**
     * Dismisses the snackbar on screen. The announcer waits for each snackbar before it handles the
     * next event (production behaviour), so a test that sends events back to back clears it first.
     */
    fun dismissSnackbar() {
        composeRule.runOnUiThread { snackbar.currentSnackbarData?.dismiss() }
        settle()
    }

    fun reselect() {
        composeRule.runOnUiThread { reselectionVersion.intValue += 1 }
        settle()
    }

    fun currentRoute(): String? = nav.currentBackStackEntry?.destination?.route

    fun count(matcher: SemanticsMatcher): Int =
        composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size

    fun string(id: Int): String = composeRule.activity.getString(id)

    fun plural(id: Int, count: Int): String = composeRule.activity.resources.getQuantityString(id, count, count)

    /**
     * The options sheet is open for [name] with its [documents] count: the header lines are siblings of
     * the sheet's Rename action, so the Search row and the hub tile underneath never count.
     */
    fun assertSheetFor(name: String, documents: Int) {
        val rename = string(R.string.rename)
        val inSheet = hasAnySibling(hasText(rename) or hasAnyDescendant(hasText(rename)))
        assertEquals("the sheet is for $name", 1, count(hasText(name) and inSheet))
        assertEquals("the sheet counts $documents documents", 1,
            count(hasText(plural(R.plurals.folder_document_count, documents)) and inSheet))
    }

    @Composable
    private fun Host() {
        val navController = rememberNavController()
        nav = navController
        Box(Modifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = startDestination) {
                composable(START) { entry ->
                    BeamScreenTheme(BeamScreen.Start) {
                        HostedRoute(DocumentsRouteEntry(DocumentsTopLevelMode.Home), navController, entry)
                    }
                }
                composable(FOLDERS) { entry ->
                    BeamScreenTheme(BeamScreen.Folders) {
                        HostedRoute(DocumentsRouteEntry(DocumentsTopLevelMode.Folders), navController, entry)
                    }
                }
                composable(LIST) { entry ->
                    val filter = requireNotNull(DocumentListFilter.fromRouteKey(entry.arguments?.getString("filter")))
                    BeamScreenTheme(BeamScreen.DocumentList) {
                        HostedRoute(
                            DocumentsRouteEntry(DocumentsTopLevelMode.Home, documentListFilter = filter),
                            navController,
                            entry
                        )
                    }
                }
                composable(DETAIL) { Text("Detail cover") }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            LaunchedEffect(snackbar) {
                snapshotFlow { snackbar.currentSnackbarData?.visuals?.message }
                    .filterNotNull()
                    .collect { shownMessages += it }
            }
        }
    }

    /** [DocumentsRoute]'s body with the ViewModel, Search's holder and the share manager given. */
    @Composable
    private fun HostedRoute(entry: DocumentsRouteEntry, navController: NavHostController, backStackEntry: NavBackStackEntry) {
        val currentEntry = remember(navController, backStackEntry) {
            DocumentsCurrentEntry(changes = navController.currentBackStackEntryFlow.map { }) {
                navController.currentBackStackEntry?.id == backStackEntry.id
            }
        }
        val chrome = DocumentsRouteChrome(
            snackbarHostState = snackbar,
            onSearchOverlayChanged = NoSearchOverlay,
            selectionChromeOwnerId = ChromeOwnerId("hosted-${backStackEntry.id}"),
            onSelectionChromeChanged = { _, published -> selectionChrome = published },
            onScanClick = {},
            onImportPdfClick = { importClicks += 1 },
            currentEntry = currentEntry,
            importPdfEnabled = importEnabled
        )
        val navigation = remember(navController) {
            DocumentsRouteNavigation(
                onNavigateToDetail = { _, _ -> navController.navigate(DETAIL) },
                onNavigateToDocumentReminder = { _, _ -> },
                onNavigateToReminders = {},
                onNavigateToSettings = {},
                onNavigateToSignDocument = { _, _ -> },
                onNavigateToDocumentList = { filter ->
                    openedLists += filter
                    navController.navigate("list/${filter.routeKey}")
                },
                onNavigateBackFromDocumentList = { navController.popBackStack() }
            )
        }.let { if (entry.documentListFilter == null) it.copy(onNavigateBackFromDocumentList = null) else it }
        val state = rememberDocumentsRouteState()
        val takeover = rememberDocumentsRouteTakeover(entry)
        val entryResetPending = viewModel.entryResetGuard.isResetPending(entry.surfaceKey)
        val viewState = rememberDocumentsRouteViewState(
            entry = entry,
            viewModel = viewModel,
            entryResetPending = entryResetPending,
            takeover = takeover
        )
        val platform = rememberDocumentsRoutePlatform()
        val share = remember(platform) { DocumentsRouteShare(platform, unusedShareManager(composeRule.activity)) }
        val onAction = rememberDocumentsRouteActionHandler(
            chrome = chrome,
            navigation = navigation,
            state = state,
            viewModel = viewModel
        )
        val folderSearch = if (entry.topLevelMode == DocumentsTopLevelMode.Folders) {
            val holder = folderSearchHolder
            FolderHubSearchBinding(
                query = holder?.query?.collectAsState()?.value.orEmpty(),
                uiState = holder?.searchUiState?.collectAsState()?.value ?: FolderHubSearchUiState(),
                createdFromSearch = state.folderCreatedFromSearch,
                tabReselectionVersion = reselectionVersion.intValue,
                onQueryChange = { holder?.setQuery(it) },
                searchRevision = holder?.searchRevision?.collectAsState()?.value ?: DocumentSearchRevision.Initial
            )
        } else {
            rememberFolderHubSearch(entry = entry, createdFromSearch = state.folderCreatedFromSearch)
        }
        DocumentsRouteEffects(
            entry = entry,
            chrome = chrome,
            state = state,
            selectedIds = viewState.selectedIds,
            viewModel = viewModel,
            takeover = takeover
        )
        DocumentsRouteEventEffect(
            chrome = chrome,
            navigation = navigation,
            state = state,
            viewModel = viewModel,
            announcerInput = DocumentsRouteAnnouncerInput(platform = platform, share = share)
        )
        val binding = documentsScreenBindingOf(
            entry = entry,
            chrome = chrome,
            viewState = viewState,
            folderSearch = folderSearch,
            callbacks = DocumentsListCallbacks(
                onAction = onAction,
                onDocumentPressStart = {},
                thumbnails = ThumbnailCallbacks(
                    onRequest = viewModel::requestThumbnail,
                    onLoadFailed = viewModel::onThumbnailLoadFailed
                ),
                onDocumentMenuExpandedChange = {}
            ),
            onNavigateBackFromDocumentList = navigation.onNavigateBackFromDocumentList
        )
        val page = rememberDocumentsPresentedPage(
            entry = entry,
            viewState = viewState,
            entryResetPending = entryResetPending
        )
        DocumentsScreen(
            binding = binding,
            page = page,
            selectedIds = viewState.selectedIds,
            overlays = DocumentsOverlayState(isScanning = false, isSaving = false),
            bulkMoveRequestVersion = state.bulkMoveRequestVersion
        )
        DocumentsRouteDialogs(state = state, onAction = viewModel::onAction)
    }

    companion object {
        const val START = "start"
        const val FOLDERS = "folders"
        const val LIST = "list/{filter}"
        const val DETAIL = "detail"

        /**
         * These tests never share. A real [ShareManager], built through its public constructor
         * (the one Hilt calls in the app) over a document store and a key provider that fail on
         * any call, stands in for the share path the announcer is built with: constructing it
         * touches neither; a share would fail at once rather than share anything.
         */
        fun unusedShareManager(context: Context): ShareManager = ShareManager(
            context = context.applicationContext,
            documentStore = unsupported(),
            privacyLogger = PrivacyLogger(),
            dispatchers = CoroutineDispatchers(Dispatchers.Main, Dispatchers.IO, Dispatchers.Default),
            cipher = DocumentEnvelopeCipher(unsupported()),
            clock = Clock.systemUTC(),
            elapsedRealtime = TimeSource.Monotonic
        )

        private inline fun <reified T : Any> unsupported(): T = Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java)
        ) { _, method, _ -> throw UnsupportedOperationException("hosted route test: ${method.name}") } as T
    }
}
