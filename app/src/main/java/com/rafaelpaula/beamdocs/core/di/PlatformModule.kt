package com.rafaelpaula.beamdocs.core.di

import android.content.Context
import com.rafaelpaula.beamdocs.BuildConfig
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.platform.AppVersionInfo
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi

/**
 * Android platform singletons and process-wide values: system services, the PDF
 * file manager, the dispatcher set, the wall clock, the monotonic time source for
 * measured durations and the build's own version info.
 */
@Module
@InstallIn(SingletonComponent::class)
object PlatformModule {

    @Provides
    @Singleton
    fun providePdfFileManager(
        @ApplicationContext context: Context,
        privacyLogger: PrivacyLogger,
        clock: Clock
    ): PdfFileManager =
        PdfFileManager(context, privacyLogger, clock)

    @Provides
    @Singleton
    fun provideContentResolver(@ApplicationContext context: Context): android.content.ContentResolver =
        context.contentResolver

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): androidx.work.WorkManager =
        androidx.work.WorkManager.getInstance(context)

    @OptIn(ExperimentalCoroutinesApi::class)
    @Provides
    @Singleton
    fun provideCoroutineDispatchers(): CoroutineDispatchers =
        CoroutineDispatchers(
            main = Dispatchers.Main,
            io = Dispatchers.IO,
            default = Dispatchers.Default,
            renderer = Dispatchers.Default.limitedParallelism(2)
        )

    /**
     * The one wall clock: dates, timestamps written to storage and comparisons with them. It
     * follows a time zone change ([SystemDefaultZoneClock]); a duration inside this process uses
     * the monotonic source below instead.
     */
    @Provides
    fun provideClock(): Clock = SystemDefaultZoneClock

    /** Durations a test needs to control; plain log durations read [TimeSource.Monotonic] directly. */
    @Provides
    fun provideMonotonicTimeSource(): TimeSource.WithComparableMarks = TimeSource.Monotonic

    @Provides
    @Singleton
    fun provideAppVersionInfo(): AppVersionInfo =
        AppVersionInfo(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE
        )
}
