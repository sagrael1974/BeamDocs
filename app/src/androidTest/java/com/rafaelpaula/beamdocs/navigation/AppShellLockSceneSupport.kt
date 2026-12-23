package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.compose.rememberNavController
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.applock.AppLockViewModel
import com.rafaelpaula.beamdocs.applock.DeviceCredential
import com.rafaelpaula.beamdocs.applock.rememberDeviceCredential
import com.rafaelpaula.beamdocs.backup.BdbakDeviceRestoreWiring
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleanupResult
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Names a document on both surfaces that can still be composed while the gate is up. */
internal const val LockedSnackbarText = "Synthetic document Alpha moved"
internal const val LockedSnackbarAction = "Synthetic undo"
internal const val LockedPreviewName = "Synthetic document Beta"

/**
 * The production [AppShellSurface] with synthetic state and the real [AppLockViewModel] over fake
 * settings with App Lock on. The destinations need Hilt and are never composed here: the shell
 * keeps them out in both states used, `Locked` and `Loading`. `Loading` shows the same snackbar and
 * covers without the gate, so it is the control that proves the probes see what lies underneath.
 */
internal class AppShellLockScene {
    var startupState by mutableStateOf<StartupState>(StartupState.Locked)
    var prepareScanFlow: (ScanFlowUiState) -> Unit = {}
    var snackbar = true

    /** Adds the production foreground / background effect, which `NavGraph` hosts beside the shell. */
    var followsLifecycle = false

    /** The context the shell reads; a test can hide a system service with it. */
    var wrapContext: (Context) -> Context = { it }

    /** The device lock the gate reads; null keeps the production owner over the scene's context. */
    var deviceCredential: DeviceCredential? = null

    /** What reached the shell under the gate: a snackbar action, a scan or an import start. */
    val reached = mutableListOf<String>()
    val registry = RecordingActivityResultRegistry()
    val cleaner = RecordingCacheCleaner()
    val viewModel = AppLockViewModel(LockOnSettings, cleaner)

    /** False while no destination graph was ever set, so no document screen was composed. */
    var destinationsComposed: () -> Boolean = { error("not composed") }
        private set

    @Composable
    fun Content() {
        val base = LocalContext.current
        val context = remember(base) { wrapContext(base) }
        val owner = remember {
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry: ActivityResultRegistry = registry
            }
        }
        CompositionLocalProvider(
            LocalContext provides context,
            LocalActivityResultRegistryOwner provides owner
        ) {
            ScannerAppTheme(themeMode = ThemeMode.LIGHT) { Shell() }
        }
    }

    @Composable
    private fun Shell() {
        val flow = rememberScanFlowUiState()
        remember(flow) { flow.also(prepareScanFlow) }
        val shell = rememberAppShellUiState()
        val navController = rememberNavController()
        destinationsComposed = { runCatching { navController.graph }.isSuccess }
        val snackbarHostState = remember { SnackbarHostState() }
        val appLockState by viewModel.uiState.collectAsState()
        val scanLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) {}
        val launchers = remember(scanLauncher) {
            ScanFlowLaunchers(
                startScan = { reached += "scan" },
                startImport = { reached += "import" },
                scanLauncher = scanLauncher,
                scannerClient = ScannerClient(ScannerOptionsFactory())
            )
        }
        if (snackbar) LaunchedEffect(snackbarHostState) {
            val result = snackbarHostState.showSnackbar(
                message = LockedSnackbarText,
                actionLabel = LockedSnackbarAction,
                duration = SnackbarDuration.Indefinite
            )
            if (result == SnackbarResult.ActionPerformed) reached += "snackbar"
        }
        val coordinator = remember { DocumentTransitionCoordinator() }
        if (followsLifecycle) {
            AppLockLifecycleEffect(
                documentTransitionCoordinator = coordinator,
                appLockViewModel = viewModel,
                appLockState = appLockState,
                scanState = ScanUiState.Idle,
                scanFlow = flow
            )
        }
        AppShellSurface(
            state = AppShellSurfaceState(
                shell = shell,
                scanFlow = flow,
                layout = deriveAppShellLayout(
                    currentRoute = Routes.DOCUMENTS,
                    documentListOrigin = DocumentListOrigin.Start,
                    startupState = startupState,
                    shell = shell,
                    scanFlow = flow,
                    documentAcquisitionInProgress = flow.active,
                    listChrome = ListChrome.settled(true),
                    isCurrentEntry = { false }
                ),
                startupState = startupState,
                currentRoute = Routes.DOCUMENTS,
                documentAcquisitionInProgress = flow.active,
                startupReveal = remember { StartupRevealGate.withoutSplash() }
            ),
            navController = navController,
            documentTransitionCoordinator = coordinator,
            snackbarHostState = snackbarHostState,
            launchers = launchers,
            appLockState = appLockState,
            appLockViewModel = viewModel,
            deviceCredential = deviceCredential ?: rememberDeviceCredential()
        )
    }
}

/**
 * Records every activity-result launch and starts nothing. With [failure] set the launch throws it
 * instead, as a failed activity start does.
 */
internal class RecordingActivityResultRegistry : ActivityResultRegistry() {
    val launches = mutableListOf<Any?>()
    var failure: RuntimeException? = null
    private var lastRequestCode: Int? = null

    /** Delivers [resultCode] to the last launch, as the activity it started would. */
    fun deliver(resultCode: Int) {
        val requestCode = checkNotNull(lastRequestCode) { "nothing was launched" }
        check(dispatchResult(requestCode, resultCode, null)) { "no launcher took the result" }
    }

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?
    ) {
        failure?.let { throw it }
        lastRequestCode = requestCode
        launches += input
    }
}

/**
 * A device without a `KeyguardManager`: no credential intent. Plain activity starts are recorded, not
 * run; a start for which [failure] returns an exception is recorded and throws it.
 */
internal class NoKeyguardContext(base: Context) : ContextWrapper(base) {
    val started = mutableListOf<Intent>()
    var failure: (Intent) -> RuntimeException? = { null }

    override fun getSystemService(name: String): Any? =
        if (name == Context.KEYGUARD_SERVICE) null else super.getSystemService(name)

    override fun startActivity(intent: Intent) {
        started += intent
        failure(intent)?.let { throw it }
    }
}

internal fun syntheticHandoffPreview() = PostScanHandoffPreview(
    bitmap = Bitmap.createBitmap(120, 170, Bitmap.Config.ARGB_8888)
        .apply { eraseColor(android.graphics.Color.WHITE) },
    pageIndex = 0,
    pageCount = 1,
    documentName = LockedPreviewName
)

/** A down and up injected into the window at screen pixels, as a finger would. */
internal fun tapOnScreen(x: Float, y: Float) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val down = SystemClock.uptimeMillis()
    listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 40).forEach { (action, time) ->
        val event = MotionEvent.obtain(down, time, action, x, y, 0)
        instrumentation.sendPointerSync(event)
        event.recycle()
    }
}

/**
 * Every text and description in the platform accessibility tree of the active window: what TalkBack
 * gets. Unlike the Compose test tree, it leaves out the nodes another node covers completely.
 */
internal fun platformAccessibilityTexts(): List<String> {
    val found = mutableListOf<String>()
    fun visit(node: AccessibilityNodeInfo?) {
        if (node == null) return
        node.refresh()
        listOfNotNull(node.text, node.contentDescription).forEach { found += it.toString() }
        for (index in 0 until node.childCount) visit(node.getChild(index))
    }
    visit(InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow)
    return found
}

private object LockOnSettings : SettingsRepository by BdbakDeviceRestoreWiring.DisabledSettingsRepository {
    override val appLockEnabledFlow: Flow<Boolean> = flowOf(true)
}

/** Counts the readable-cache wipes and deletes nothing. */
internal class RecordingCacheCleaner : SensitiveOperationCacheCleaner {
    var wipes = 0
        private set

    override fun clearReadableCaches(includeExternalScannerCache: Boolean): SensitiveOperationCacheCleanupResult {
        wipes++
        return SensitiveOperationCacheCleanupResult(deletedFiles = 0, failedDeletes = 0)
    }
}
