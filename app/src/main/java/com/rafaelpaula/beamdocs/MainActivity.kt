package com.rafaelpaula.beamdocs

import android.os.Bundle
import android.content.ComponentCallbacks2
import androidx.appcompat.app.AppCompatActivity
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
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.navigation.NavGraph
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.file.PdfFirstPagePreviewCache
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.migration.DocumentStorageMigrationScheduler
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.signatures.ui.SignaturesInPlaceSigningUi
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var documentStorageMigrationScheduler: DocumentStorageMigrationScheduler

    @Inject
    lateinit var artifactMaterializationScheduler: ArtifactMaterializationScheduler

    @Inject
    lateinit var privacyLogger: PrivacyLogger

    @Inject
    lateinit var firstPagePreviewCache: PdfFirstPagePreviewCache

    override fun onCreate(savedInstanceState: Bundle?) {
        val onCreateStartedAt = System.currentTimeMillis()
        DebugTimelineLogger.mark(
            "activity.on_create.start",
            "savedState" to (savedInstanceState != null)
        )
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val migrationEnqueueStartedAt = System.currentTimeMillis()
        documentStorageMigrationScheduler.enqueue()
        artifactMaterializationScheduler.enqueue()
        privacyLogger.debug(
            SafeErrorCode.of("storage_migration_enqueue_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - migrationEnqueueStartedAt)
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

        val setContentStartedAt = System.currentTimeMillis()
        DebugTimelineLogger.mark("activity.set_content.start")
        setContent {
            LaunchedEffect(Unit) {
                DebugTimelineLogger.mark("activity.first_composition")
                privacyLogger.debug(
                    SafeErrorCode.of("main_activity_first_composition_timing"),
                    PrivacyMetadata.of(
                        "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - setContentStartedAt)
                    )
                )
            }
            val themeMode by settingsRepository.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)

            ScannerAppTheme(themeMode = themeMode) {
                // Composition root binds the signing feature into the document host,
                // so neither feature module has to depend on the other.
                CompositionLocalProvider(
                    LocalInPlaceSigningUi provides SignaturesInPlaceSigningUi
                ) {
                    NavGraph()
                }
            }
        }
        privacyLogger.debug(
            SafeErrorCode.of("main_activity_on_create_timing"),
            PrivacyMetadata.of(
                "durationMs" to PrivacySafeString.count(System.currentTimeMillis() - onCreateStartedAt),
                "savedState" to PrivacySafeString.flag(savedInstanceState != null)
            )
        )
        DebugTimelineLogger.mark("activity.on_create.end")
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
