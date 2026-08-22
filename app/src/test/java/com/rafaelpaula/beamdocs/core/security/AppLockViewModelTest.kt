package com.rafaelpaula.beamdocs.core.security

import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialStateKeepsAppContentBlockedUntilSettingLoads() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val cacheCleaner = RecordingCacheCleaner()
        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        assertTrue(viewModel.uiState.value.isInitializing)
        assertFalse(viewModel.uiState.value.isLocked)

        appLockFlow.emit(true)
        runCurrent()

        assertFalse(viewModel.uiState.value.isInitializing)
        assertTrue(viewModel.uiState.value.appLockEnabled)
        assertTrue(viewModel.uiState.value.isLocked)
    }

    @Test
    fun backgroundImmediatelyLocksContentWhenAppLockIsEnabled() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val cacheCleaner = RecordingCacheCleaner()
        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        appLockFlow.emit(true)
        runCurrent()

        viewModel.onUnlockSucceeded(nowMillis = 1_000L)

        assertFalse(viewModel.uiState.value.isLocked)

        viewModel.onAppBackgrounded(nowMillis = 2_000L)

        assertTrue(viewModel.uiState.value.isLocked)
        assertEquals(2_000L, viewModel.uiState.value.lastBackgroundedAtMillis)
        assertEquals(listOf(true), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun backgroundDoesNotLockContentWhenAppLockIsDisabled() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val cacheCleaner = RecordingCacheCleaner()
        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        appLockFlow.emit(false)
        runCurrent()

        viewModel.onUnlockSucceeded(nowMillis = 1_000L)
        viewModel.onAppBackgrounded(nowMillis = 2_000L)

        assertFalse(viewModel.uiState.value.isLocked)
        assertEquals(null, viewModel.uiState.value.lastBackgroundedAtMillis)
        assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun backgroundKeepsExternalScannerCacheWhenScannerIsActive() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        val cacheCleaner = RecordingCacheCleaner()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        appLockFlow.emit(true)
        runCurrent()
        viewModel.onUnlockSucceeded(nowMillis = 1_000L)

        viewModel.onAppBackgrounded(nowMillis = 2_000L, externalScannerActive = true)

        assertTrue(viewModel.uiState.value.isLocked)
        assertEquals(listOf(false), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun configurationChangeDoesNotLockContentWhenAppLockIsEnabled() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        val cacheCleaner = RecordingCacheCleaner()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        appLockFlow.emit(true)
        runCurrent()
        viewModel.onUnlockSucceeded(nowMillis = 1_000L)

        viewModel.onAppBackgrounded(
            nowMillis = 2_000L,
            configurationChangeInProgress = true
        )

        assertFalse(viewModel.uiState.value.isLocked)
        assertEquals(null, viewModel.uiState.value.lastBackgroundedAtMillis)
        assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun repeatedEnabledSettingEmissionDoesNotRelockActiveSession() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        val cacheCleaner = RecordingCacheCleaner()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        appLockFlow.emit(true)
        runCurrent()
        viewModel.onUnlockSucceeded(nowMillis = 1_000L)

        appLockFlow.emit(true)
        runCurrent()

        assertFalse(viewModel.uiState.value.isLocked)
        assertEquals(null, viewModel.uiState.value.lastBackgroundedAtMillis)
    }

    @Test
    fun trustedExternalActivityDoesNotRelockButNextBackgroundStillLocks() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        val cacheCleaner = RecordingCacheCleaner()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        appLockFlow.emit(true)
        runCurrent()
        viewModel.onUnlockSucceeded(nowMillis = 1_000L)

        viewModel.onTrustedExternalActivityStarted()
        viewModel.onAppBackgrounded(nowMillis = 2_000L)

        assertFalse(viewModel.uiState.value.isLocked)
        assertEquals(null, viewModel.uiState.value.lastBackgroundedAtMillis)
        assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)

        viewModel.onAppForegrounded(nowMillis = 3_000L)
        viewModel.onAppBackgrounded(nowMillis = 4_000L)

        assertTrue(viewModel.uiState.value.isLocked)
        assertEquals(4_000L, viewModel.uiState.value.lastBackgroundedAtMillis)
        assertEquals(listOf(true), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun `enabling app lock from settings does not gate the return from the credential dialog`() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        val cacheCleaner = RecordingCacheCleaner()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        appLockFlow.emit(false)
        runCurrent()

        // The system credential dialog backgrounds BeamDocs while App Lock is still off.
        viewModel.onAppBackgrounded(nowMillis = 1_000L)
        viewModel.onAppForegrounded(nowMillis = 2_000L)

        // Settings persists the setting and reports the confirmed credential.
        viewModel.onUnlockSucceeded(nowMillis = 2_000L)
        appLockFlow.emit(true)
        runCurrent()

        assertTrue(viewModel.uiState.value.appLockEnabled)
        assertFalse(viewModel.uiState.value.isLocked)
        assertEquals(null, viewModel.uiState.value.lastBackgroundedAtMillis)
    }

    @Test
    fun `real background after enabling app lock from settings still locks immediately`() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        val cacheCleaner = RecordingCacheCleaner()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()

        appLockFlow.emit(false)
        runCurrent()

        viewModel.onAppBackgrounded(nowMillis = 1_000L)
        viewModel.onAppForegrounded(nowMillis = 2_000L)
        viewModel.onUnlockSucceeded(nowMillis = 2_000L)
        appLockFlow.emit(true)
        runCurrent()

        assertFalse(viewModel.uiState.value.isLocked)

        viewModel.onAppBackgrounded(nowMillis = 3_000L)
        viewModel.onAppForegrounded(nowMillis = 4_000L)

        assertTrue(viewModel.uiState.value.isLocked)
        assertEquals(3_000L, viewModel.uiState.value.lastBackgroundedAtMillis)
        assertEquals(listOf(true), cacheCleaner.includeExternalScannerCacheCalls)
    }

    private class RecordingCacheCleaner : SensitiveOperationCacheCleaner {
        val includeExternalScannerCacheCalls = mutableListOf<Boolean>()

        override fun clearReadableCaches(
            includeExternalScannerCache: Boolean
        ): SensitiveOperationCacheCleanupResult {
            includeExternalScannerCacheCalls += includeExternalScannerCache
            return SensitiveOperationCacheCleanupResult(deletedFiles = 0, failedDeletes = 0)
        }
    }
}
