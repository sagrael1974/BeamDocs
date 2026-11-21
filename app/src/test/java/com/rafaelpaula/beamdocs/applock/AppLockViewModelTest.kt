package com.rafaelpaula.beamdocs.applock

import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleanupResult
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

        viewModel.onUnlockSucceeded()

        assertFalse(viewModel.uiState.value.isLocked)

        viewModel.onAppBackgrounded()

        assertTrue(viewModel.uiState.value.isLocked)
        assertTrue(viewModel.uiState.value.backgroundedSinceUnlock)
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

        viewModel.onUnlockSucceeded()
        viewModel.onAppBackgrounded()

        assertFalse(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.backgroundedSinceUnlock)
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
        viewModel.onUnlockSucceeded()

        viewModel.onAppBackgrounded(externalScannerActive = true)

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
        viewModel.onUnlockSucceeded()

        viewModel.onAppBackgrounded(
            configurationChangeInProgress = true
        )

        assertFalse(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.backgroundedSinceUnlock)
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
        viewModel.onUnlockSucceeded()

        appLockFlow.emit(true)
        runCurrent()

        assertFalse(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.backgroundedSinceUnlock)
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
        viewModel.onUnlockSucceeded()

        viewModel.onTrustedExternalActivityStarted()
        viewModel.onAppBackgrounded()

        assertFalse(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.backgroundedSinceUnlock)
        assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)

        viewModel.onAppForegrounded()
        viewModel.onAppBackgrounded()

        assertTrue(viewModel.uiState.value.isLocked)
        assertTrue(viewModel.uiState.value.backgroundedSinceUnlock)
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
        viewModel.onAppBackgrounded()
        viewModel.onAppForegrounded()

        // Settings persists the setting and reports the confirmed credential.
        viewModel.onUnlockSucceeded()
        appLockFlow.emit(true)
        runCurrent()

        assertTrue(viewModel.uiState.value.appLockEnabled)
        assertFalse(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.backgroundedSinceUnlock)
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

        viewModel.onAppBackgrounded()
        viewModel.onAppForegrounded()
        viewModel.onUnlockSucceeded()
        appLockFlow.emit(true)
        runCurrent()

        assertFalse(viewModel.uiState.value.isLocked)

        viewModel.onAppBackgrounded()
        viewModel.onAppForegrounded()

        assertTrue(viewModel.uiState.value.isLocked)
        assertTrue(viewModel.uiState.value.backgroundedSinceUnlock)
        assertEquals(listOf(true), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun `return to the foreground stays locked until authentication succeeds`() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        val cacheCleaner = RecordingCacheCleaner()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository, cacheCleaner)
        runCurrent()
        appLockFlow.emit(true)
        runCurrent()
        viewModel.onUnlockSucceeded()

        viewModel.onAppBackgrounded()
        viewModel.onAppForegrounded()

        // No time input decides this: however long the app was away, and wherever the device
        // clock was set meanwhile, every re-check before an unlock keeps the lock.
        assertTrue(viewModel.uiState.value.isLocked)
        viewModel.refreshLockState()
        appLockFlow.emit(true)
        runCurrent()
        assertTrue(viewModel.uiState.value.isLocked)

        viewModel.onUnlockSucceeded()

        assertFalse(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.backgroundedSinceUnlock)
    }

    @Test
    fun `a new view model with app lock enabled is locked once the setting loads`() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository, RecordingCacheCleaner())
        runCurrent()
        appLockFlow.emit(true)
        runCurrent()
        viewModel.onAppForegrounded()

        assertTrue(viewModel.uiState.value.isLocked)
        assertFalse(viewModel.uiState.value.unlockedInThisProcess)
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
