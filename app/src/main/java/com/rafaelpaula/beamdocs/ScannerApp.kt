package com.rafaelpaula.beamdocs

import android.app.Application
import androidx.work.Configuration
import androidx.hilt.work.HiltWorkerFactory
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.rafaelpaula.beamdocs.core.ui.components.beamImageLoaderBuilder
import com.rafaelpaula.beamdocs.core.file.ProcessStartBoundary
import com.rafaelpaula.beamdocs.core.notifications.DocumentReminderChannel
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.Clock
import javax.inject.Inject

@HiltAndroidApp
class ScannerApp : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var savedSignatureRepository: SavedSignatureRepository

    @Inject
    lateinit var smartNamingShadowStatsRepository: SmartNamingShadowStatsRepository

    @Inject
    lateinit var processStartBoundary: ProcessStartBoundary

    @Inject
    lateinit var clock: Clock

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        beamImageLoaderBuilder(context).build()

    override fun onCreate() {
        super.onCreate()
        // Fixed before anything else runs (no IO): the startup sweep of a killed process's
        // plaintext temps (SEC2e) only removes files older than this moment minus its margin.
        processStartBoundary.record(clock.millis())
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        // The due-date channel exists from the first launch, not from the first reminder that
        // fires: until it exists the system reports it as enabled, so the reminder sheet cannot
        // tell the user their due-date notifications are switched off.
        DocumentReminderChannel.ensure(
            context = this,
            channelName = getString(R.string.reminder_notification_channel_name)
        )
        // A one-off signing signature must not survive across app launches.
        appScope.launch { savedSignatureRepository.clearTransient() }
    }
}
