package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchStateHolder
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler

internal typealias StartReturnRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

/**
 * The Start return tests' world: the real [DocumentsViewModel] over the in-memory fakes, its stream
 * mapping on a test dispatcher the test drives independently of the Compose clock, and the routes
 * composed through [ProductionBindingRoute]. Synthetic documents only; nothing is logged.
 */
internal class StartReturnScene(private val composeRule: StartReturnRule) {
    val scheduler = TestCoroutineScheduler()
    lateinit var repository: FakeDocumentsRepository
        private set
    lateinit var viewModel: DocumentsViewModel
        private set
    lateinit var lifecycle: RouteLifecycle
        private set

    /** What each route's last applied composition presented, by surface. */
    val presented = mutableMapOf<RouteEntryResetGuard.SurfaceKey, DocumentsPresentedPage>()

    /** The composed route instance last seen per surface: one takeover is remembered per instance. */
    val instances = mutableMapOf<RouteEntryResetGuard.SurfaceKey, DocumentsRouteTakeover>()

    /** The route instances composed now. */
    val composedInstances = mutableSetOf<DocumentsRouteTakeover>()

    /** Start's preview reads, when [controlRecentReads] replaced them. */
    val recentReads = MutableStateFlow<RecentRead>(RecentRead.Hold)

    /** Each route's `onHomeEmptyChanged` report, as the app's Start destination forwards it to the shell. */
    var onHomeEmptyChanged: (RouteEntryResetGuard.SurfaceKey, Boolean) -> Unit = { _, _ -> }

    /** Sees every action the screen sends before the ViewModel does (S3-B2a, A2: one `ChangeSortOrder`). */
    var actionObserver: ((DocumentsAction) -> Unit)? = null

    /** The shell's Dokumenty tab reselect counter, as `foldersTabReselectionVersion` carries it. */
    val foldersTabReselectionVersion = mutableIntStateOf(0)

    /** Dokumenty's own search over the fakes, when [start] was asked for it; null keeps a blank stub. */
    var folderSearchHolder: FolderHubSearchStateHolder? = null
        private set

    /** [recent], when given, replaces Start's preview reads before the first one starts. */
    fun start(
        items: List<DocumentItem>,
        folders: FakeFoldersRepository = FakeFoldersRepository(),
        recent: RecentRead? = null,
        reminders: List<DocumentReminder> = emptyList(),
        folderSearch: Boolean = false,
        content: @Composable () -> Unit
    ) {
        repository = FakeDocumentsRepository(items)
        recent?.let(::controlRecentReads)
        composeRule.runOnUiThread {
            lifecycle = RouteLifecycle()
            val dispatcher = StandardTestDispatcher(scheduler)
            viewModel = createDocumentsViewModel(
                dispatcher = dispatcher,
                repository = repository,
                remindersRepository = FakeDocumentRemindersRepository(reminders),
                foldersRepository = folders
            )
            if (folderSearch) {
                folderSearchHolder = FolderHubSearchStateHolder(
                    savedStateHandle = SavedStateHandle(),
                    foldersRepository = folders,
                    documentsRepository = repository,
                    stringResourceProvider = FakeStringResourceProvider(),
                    dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher),
                    dateContextSource = DocumentListDateContextSource(
                        systemTimeChanges = { emptyFlow() },
                        clock = Clock.fixed(Instant.parse("2026-09-15T10:00:00Z"), ZoneOffset.UTC)
                    )
                )
            }
        }
        composeRule.setContent { ScannerAppTheme { content() } }
    }

    /** Start's preview reads follow [recentReads] from now on: emit, fail or hold. */
    fun controlRecentReads(initial: RecentRead) {
        recentReads.value = initial
        repository.recentSource = recentReads.transform { read ->
            when (read) {
                is RecentRead.Documents -> emit(read.items)
                RecentRead.Fail -> throw IOException("synthetic preview failure")
                RecentRead.Hold -> Unit
            }
        }
    }

    fun tearDown() {
        if (::viewModel.isInitialized) composeRule.runOnUiThread { viewModel.viewModelScope.cancel() }
    }

    /** Runs the streams' held work and lets the main thread deliver it, a few rounds deep. */
    fun settle() {
        repeat(SETTLE_ROUNDS) {
            scheduler.advanceTimeBy(SETTLE_STEP_MILLIS)
            scheduler.runCurrent()
            composeRule.waitForIdle()
        }
    }

    /**
     * Runs [change] with the clock held and calls [eachFrame] after each of [count] frames, f0 being
     * the first; the streams' work stays held unless [eachFrame] runs it. Then settles.
     */
    fun stepFrames(phase: String, count: Int, change: () -> Unit, eachFrame: (Int) -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread(change)
        try {
            repeat(count) { frame ->
                composeRule.mainClock.advanceTimeByFrame()
                try {
                    eachFrame(frame)
                } catch (failure: AssertionError) {
                    throw AssertionError("$phase, frame $frame: ${failure.message}", failure)
                }
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        settle()
    }

    /** Start's preview reads so far: each read asks for the preview and for the recent count. */
    val previewReads: Int
        get() = repository.recentDocumentLimits.count { it == HOME_RECENT_PREVIEW_LIMIT }

    fun pageOf(entry: DocumentsRouteEntry): DocumentsPresentedPage? = presented[entry.surfaceKey]

    fun count(matcher: SemanticsMatcher): Int =
        composeRule.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size

    fun cardCount(id: Long): Int = count(card(id))

    /** Which of [ids] have a composed Start card. */
    fun composedCards(ids: LongRange = 1L..MAX_DOCUMENTS): Set<Long> = ids.filter { cardCount(it) > 0 }.toSet()

    fun startHeader(): StartHeader = StartHeader(
        topBar = count(hasTestTag(DocumentListTestTags.TopBar)),
        searchField = count(hasTestTag(DocumentListTestTags.HomeSearchField) and hasAnyAncestor(hasTestTag(DocumentListTestTags.TopBar))),
        addFile = count(hasContentDescription(string(R.string.home_add_file))),
        skeleton = count(hasTestTag(DocumentListTestTags.HomeLoadingSkeleton))
    )

    fun string(id: Int): String = composeRule.activity.getString(id)

    fun plural(id: Int, count: Int): String = composeRule.activity.resources.getQuantityString(id, count, count)

    fun capture(): ImageBitmap = composeRule.onRoot().captureToImage()

    /** Mean distance of the luminance from the screen's background over rows [from, to). */
    fun ink(image: ImageBitmap, from: Int, to: Int): Float {
        val background = luminance(image.toPixelMap(BACKGROUND_PROBE, image.height - BACKGROUND_PROBE, 1, 1)[0, 0])
        val top = from.coerceIn(0, image.height - 1)
        val height = (to - top).coerceIn(1, image.height - top)
        val map = image.toPixelMap(0, top, image.width, height)
        var sum = 0.0
        var samples = 0
        for (y in 0 until height step INK_STEP) {
            for (x in 0 until image.width step INK_STEP) {
                sum += abs(luminance(map[x, y]) - background)
                samples++
            }
        }
        return (sum / samples.coerceAtLeast(1)).toFloat()
    }

    private fun luminance(color: androidx.compose.ui.graphics.Color): Float =
        0.299f * color.red + 0.587f * color.green + 0.114f * color.blue

    fun card(id: Long): SemanticsMatcher =
        hasTestTag(DocumentListTestTags.HomeRecentCard) and hasAnyDescendant(hasText("Document $id", substring = true))

    data class StartHeader(val topBar: Int, val searchField: Int, val addFile: Int, val skeleton: Int)

    sealed interface RecentRead {
        data class Documents(val items: List<DocumentItem>) : RecentRead
        data object Fail : RecentRead
        data object Hold : RecentRead
    }

    /** The routes' own lifecycle, which a test stops and resumes as the navigation would. */
    class RouteLifecycle : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry

        fun moveTo(state: Lifecycle.State) {
            registry.currentState = state
        }
    }

    /**
     * [DocumentsRoute] as it is composed, without the share manager, the event effect and the
     * dialogs: the share manager is resolved from the app's Hilt graph, which these tests have not.
     * Every presented page is recorded under its surface once its composition applies. The route
     * runs under [lifecycle], the screens around it under the activity's. A Box host has no back
     * stack, so it says itself whether the route is the current entry.
     */
    @Composable
    fun ProductionBindingRoute(entry: DocumentsRouteEntry, isCurrentBackStackEntry: Boolean) {
        val isCurrent = rememberUpdatedState(isCurrentBackStackEntry)
        val currentEntry = remember { DocumentsCurrentEntry(snapshotFlow { isCurrent.value }.map { }) { isCurrent.value } }
        CompositionLocalProvider(LocalLifecycleOwner provides lifecycle) {
            RouteBinding(entry, currentEntry, onNavigateBackFromDocumentList = null)
        }
    }

    /**
     * The same route as a `NavHost` destination: it runs under the destination's own lifecycle, its
     * current-entry input is derived from the back stack as the app derives it
     * (`NavController.documentsCurrentEntry` in :app, which :feature:document cannot call: navigation
     * types stay in :app's main code), and a nested list gets the app's Back callback, a pop of the
     * back stack.
     */
    @Composable
    fun NavHostRoute(entry: DocumentsRouteEntry, navController: NavController, backStackEntry: NavBackStackEntry) {
        val currentEntry = remember(navController, backStackEntry) {
            DocumentsCurrentEntry(changes = navController.currentBackStackEntryFlow.map { }) {
                navController.currentBackStackEntry?.id == backStackEntry.id
            }
        }
        val onNavigateBack: () -> Unit = remember(navController) { { navController.popBackStack() } }
        RouteBinding(
            entry = entry,
            currentEntry = currentEntry,
            onNavigateBackFromDocumentList = onNavigateBack.takeIf { entry.documentListFilter != null }
        )
    }

    @Composable
    private fun RouteBinding(
        entry: DocumentsRouteEntry,
        currentEntry: DocumentsCurrentEntry,
        onNavigateBackFromDocumentList: (() -> Unit)?
    ) {
        val snackbar = remember { SnackbarHostState() }
        val chrome = DocumentsRouteChrome(
            snackbarHostState = snackbar,
            onSearchOverlayChanged = NoSearchOverlay,
            selectionChromeOwnerId = ChromeOwnerId("start-return-test"),
            onSelectionChromeChanged = { _, _ -> },
            onScanClick = {},
            onImportPdfClick = {},
            currentEntry = currentEntry
        )
        val state = rememberDocumentsRouteState()
        val takeover = rememberDocumentsRouteTakeover(entry)
        val entryResetPending = viewModel.entryResetGuard.isResetPending(entry.surfaceKey)
        val viewState = rememberDocumentsRouteViewState(
            entry = entry,
            viewModel = viewModel,
            entryResetPending = entryResetPending,
            takeover = takeover
        )
        // Folders' own search resolves a Hilt state holder; these tests have no Hilt graph, so a
        // test that searches gets the holder built over the fakes and the others a blank stub.
        val folderSearch = if (entry.topLevelMode == DocumentsTopLevelMode.Folders) {
            val holder = folderSearchHolder
            val query = holder?.query?.collectAsState()?.value.orEmpty()
            val searchState = holder?.searchUiState?.collectAsState()?.value ?: FolderHubSearchUiState()
            FolderHubSearchBinding(
                query = query,
                uiState = searchState,
                createdFromSearch = state.folderCreatedFromSearch,
                tabReselectionVersion = foldersTabReselectionVersion.intValue,
                onQueryChange = { holder?.setQuery(it) }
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
        val binding = documentsScreenBindingOf(
            entry = entry,
            chrome = chrome,
            viewState = viewState,
            folderSearch = folderSearch,
            callbacks = DocumentsListCallbacks(
                onAction = { action ->
                    actionObserver?.invoke(action)
                    viewModel.onAction(action)
                },
                onDocumentPressStart = {},
                thumbnails = ThumbnailCallbacks(
                    onRequest = viewModel::requestThumbnail,
                    onLoadFailed = viewModel::onThumbnailLoadFailed
                ),
                onDocumentMenuExpandedChange = {}
            ),
            onNavigateBackFromDocumentList = onNavigateBackFromDocumentList
        )
        val page = rememberDocumentsPresentedPage(
            entry = entry,
            viewState = viewState,
            entryResetPending = entryResetPending
        )
        SideEffect {
            presented[entry.surfaceKey] = page
            instances[entry.surfaceKey] = takeover
        }
        DisposableEffect(takeover) {
            composedInstances += takeover
            onDispose { composedInstances -= takeover }
        }
        DocumentsScreen(
            binding = binding,
            page = page,
            selectedIds = viewState.selectedIds,
            overlays = DocumentsOverlayState(isScanning = false, isSaving = false),
            onHomeEmptyChanged = { onHomeEmptyChanged(entry.surfaceKey, it) }
        )
    }

    companion object {
        const val MAX_DOCUMENTS = 8L
        const val SETTLE_ROUNDS = 6
        const val SETTLE_STEP_MILLIS = 500L
        private const val BACKGROUND_PROBE = 4
        private const val INK_STEP = 2

        /** Newest first, as the recent query returns them; synthetic, without thumbnails. */
        fun documents(count: Int): List<DocumentItem> =
            (count.toLong() downTo 1L).map { id -> viewModelTestDocument(id = id, thumbnailRef = null) }
    }
}

internal val startEntry = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Home)

internal fun DocumentsPresentedPage?.kind(): String = when (val state = this?.uiState) {
    null -> "none"
    DocumentsUiState.Loading -> "Loading"
    is DocumentsUiState.Error -> "Error"
    is DocumentsUiState.Empty -> "Empty(${state.resultIdentity.label()})"
    is DocumentsUiState.Success -> "Success(${state.resultIdentity.label()})"
}

private fun DocumentsResultIdentity?.label(): String = when (this) {
    null -> "none"
    is DocumentsResultIdentity.Library -> "Library"
    else -> "HomePreview"
}
