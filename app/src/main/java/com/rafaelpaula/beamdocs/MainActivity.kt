package com.rafaelpaula.beamdocs

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.content.ComponentCallbacks2
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import androidx.lifecycle.lifecycleScope
import kotlin.time.TimeSource
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.navigation.NavGraph
import com.rafaelpaula.beamdocs.navigation.ReminderDeepLinkIntent
import com.rafaelpaula.beamdocs.navigation.ReminderDeepLinkRequests
import com.rafaelpaula.beamdocs.navigation.StartupRevealGate
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.file.PdfFirstPagePreviewCache
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.debug.StartupStateProbe
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.startup.DocumentsStartupMaintenance
import com.rafaelpaula.beamdocs.signatures.ui.SignaturesInPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var artifactMaterializationScheduler: ArtifactMaterializationScheduler

    @Inject
    lateinit var privacyLogger: PrivacyLogger

    @Inject
    lateinit var firstPagePreviewCache: PdfFirstPagePreviewCache

    @Inject
    lateinit var reminderDeepLinkRequests: ReminderDeepLinkRequests

    @Inject
    lateinit var startupMaintenance: dagger.Lazy<DocumentsStartupMaintenance>

    /**
     * AppCompat resolves the night mode here, and the framework paints the window from the
     * theme moments later - both before [onCreate]. The chosen light/dark mode therefore has to
     * be in place by now, or every activity creation, a language change included, briefly shows
     * the system theme instead of the app's own.
     */
    override fun attachBaseContext(newBase: Context) {
        AppNightMode.applyPersisted(newBase)
        super.attachBaseContext(newBase)
    }

    private val startupRevealCap = Handler(Looper.getMainLooper())

    /** The splash, held over the first frames until the reveal. */
    private var heldSplash: SplashScreenViewProvider? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Time zero of the start-up splash: its cap counts from here, on the monotonic clock.
        val startedAtUptimeMillis = SystemClock.uptimeMillis()
        StartupStateProbe.begin(savedState = savedInstanceState != null)
        val startupRevealGate = installStartupReveal(startedAtUptimeMillis)
        // attachBaseContext already applied it; read back only so the first composition starts
        // from the chosen theme instead of waiting for DataStore to answer.
        val initialThemeMode = AppNightMode.persistedMode(this)
        val onCreateStartedAt = TimeSource.Monotonic.markNow()
        DebugTimelineLogger.mark(
            "activity.on_create.start",
            "savedState" to (savedInstanceState != null)
        )
        super.onCreate(savedInstanceState)
        // Only a fresh launch: the launch intent outlives a rotation, and re-reading it
        // there would drag the user back to the document long after the tap was handled.
        if (savedInstanceState == null) {
            submitReminderDeepLinkRequest(intent)
        }
        enableEdgeToEdge()
        val materializationEnqueueStartedAt = TimeSource.Monotonic.markNow()
        artifactMaterializationScheduler.enqueue()
        privacyLogger.debug(
            SafeErrorCode.of("artifact_materialization_enqueue_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(materializationEnqueueStartedAt.elapsedNow().inWholeMilliseconds)
            )
        )

        // Sync locale with preferences before setting content
        lifecycleScope.launch {
            settingsRepository.languageFlow.collect { lang ->
                val currentLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
                val targetLocales = if (lang == "system") {
                    androidx.core.os.LocaleListCompat.getEmptyLocaleList()
                } else {
                    androidx.core.os.LocaleListCompat.forLanguageTags(lang)
                }

                if (currentLocales.toLanguageTags() != targetLocales.toLanguageTags()) {
                    androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(targetLocales)
                }
            }
        }

        val setContentStartedAt = TimeSource.Monotonic.markNow()
        DebugTimelineLogger.mark("activity.set_content.start")
        setContent {
            // The first screen the user sees at rest is the fully drawn one.
            ReportDrawnWhen { !startupRevealGate.holding }
            LaunchedEffect(Unit) {
                DebugTimelineLogger.mark("activity.first_composition")
                privacyLogger.debug(
                    SafeErrorCode.of("main_activity_first_composition_timing"),
                    PrivacyMetadata.of(
                        "durationMs" to PrivacySafeString.count(setContentStartedAt.elapsedNow().inWholeMilliseconds)
                    )
                )
            }
            val themeMode by settingsRepository.themeModeFlow.collectAsState(initial = initialThemeMode)
            LaunchedEffect(themeMode) {
                AppNightMode.remember(this@MainActivity, themeMode)
            }

            ScannerAppTheme(themeMode = themeMode) {
                // Composition root binds the signing feature into the document host,
                // so neither feature module has to depend on the other.
                CompositionLocalProvider(
                    LocalInPlaceSigningUi provides SignaturesInPlaceSigningUi
                ) {
                    NavGraph(
                        startupRevealGate = startupRevealGate,
                        // Runs once per process, after the library stayed visible and active.
                        runStartupMaintenance = { eligible -> startupMaintenance.get().startAfterDwell(eligible) }
                    )
                }
            }
        }
        privacyLogger.debug(
            SafeErrorCode.of("main_activity_on_create_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(onCreateStartedAt.elapsedNow().inWholeMilliseconds),
                "savedState" to PrivacySafeString.flag(savedInstanceState != null)
            )
        )
        DebugTimelineLogger.mark("activity.on_create.end")
    }

    /**
     * Keeps the splash over the app until the shell's [StartupRevealGate] lets the first screen
     * through at rest, or until its cap. The splash has to be installed before `super.onCreate`.
     *
     * The splash is taken over as a view and held on top, rather than kept with a keep-on-screen
     * condition: that condition withholds every draw, and Compose measures and lays out a changed
     * screen as it draws, so Start could never lay out the result the gate waits for.
     */
    private fun installStartupReveal(startedAtUptimeMillis: Long): StartupRevealGate {
        val splashScreen = installSplashScreen()
        val gate = StartupRevealGate(
            startedAtUptimeMillis = startedAtUptimeMillis,
            onRevealed = { reason ->
                DebugTimelineLogger.mark("startup.reveal", "reason" to reason.name)
                StartupStateProbe.reveal(reason.name)
                // A report arrives while Compose lays out inside a draw; the view tree is not
                // changed from there.
                startupRevealCap.post {
                    heldSplash?.remove()
                    heldSplash = null
                }
            }
        )
        splashScreen.setOnExitAnimationListener { splash ->
            if (gate.holding) heldSplash = splash else splash.remove()
        }
        // The cap applies even when nothing recomposes to ask again.
        startupRevealCap.postAtTime({ gate.onCapReached() }, startedAtUptimeMillis + gate.capMillis)
        startupRevealCap.postAtTime({ gate.onCapReached() }, startedAtUptimeMillis + gate.startupStateCapMillis)
        return gate
    }

    override fun onDestroy() {
        startupRevealCap.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    /**
     * The reminder notification targets this activity with an explicit intent and
     * `FLAG_ACTIVITY_SINGLE_TOP`, so a tap while the app is already running arrives here
     * rather than in [onCreate]. [setIntent] keeps [getIntent] in sync with what was
     * delivered, so a later configuration change does not replay the launch intent.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        submitReminderDeepLinkRequest(intent)
    }

    /**
     * Only hands the request over. Whether it is safe to navigate is the shell's call, made
     * once App Lock, the welcome flow and any active scan have settled.
     */
    private fun submitReminderDeepLinkRequest(intent: Intent?) {
        val documentId = ReminderDeepLinkIntent.readDocumentId(intent) ?: return
        reminderDeepLinkRequests.submit(documentId)
    }

    override fun onRestart() {
        super.onRestart()
        DebugTimelineLogger.mark("activity.on_restart")
    }

    override fun onStart() {
        super.onStart()
        DebugTimelineLogger.mark("activity.on_start")
    }

    override fun onResume() {
        super.onResume()
        DebugTimelineLogger.mark("activity.on_resume")
    }

    override fun onPause() {
        DebugTimelineLogger.mark("activity.on_pause")
        super.onPause()
    }

    override fun onStop() {
        DebugTimelineLogger.mark("activity.on_stop")
        super.onStop()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            lifecycleScope.launch {
                firstPagePreviewCache.onTrimMemory()
            }
        }
    }
}
