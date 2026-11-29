package com.rafaelpaula.beamdocs.applock

import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleanupResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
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

    // I3s: a scanner start that failed after its launch returned (AC4-AC6, AC5b)

    @Test
    fun `failed scanner start before any background disarms and the next background locks`() = runTest(dispatcher) {
        val cacheCleaner = RecordingCacheCleaner()
        val viewModel = unlockedViewModel(cacheCleaner)
        val before = viewModel.uiState.value

        viewModel.onTrustedExternalActivityStarted()
        viewModel.onTrustedExternalActivityNotStarted()

        assertEquals(before, viewModel.uiState.value)
        assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)

        viewModel.onAppBackgrounded()

        assertTrue(viewModel.uiState.value.isLocked)
        assertTrue(viewModel.uiState.value.backgroundedSinceUnlock)
        assertEquals(listOf(true), cacheCleaner.includeExternalScannerCacheCalls)

        viewModel.onAppForegrounded()

        assertTrue(viewModel.uiState.value.isLocked)
        viewModel.onUnlockSucceeded()
        assertFalse(viewModel.uiState.value.isLocked)
    }

    @Test
    fun `failed scanner start after a skipped background applies that background`() = runTest(dispatcher) {
        val cacheCleaner = RecordingCacheCleaner()
        val viewModel = unlockedViewModel(cacheCleaner)

        viewModel.onTrustedExternalActivityStarted()
        viewModel.onAppBackgrounded(externalScannerActive = true)

        assertFalse(viewModel.uiState.value.isLocked)
        assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)

        viewModel.onTrustedExternalActivityNotStarted()

        assertTrue(viewModel.uiState.value.backgroundedSinceUnlock)
        assertTrue(viewModel.uiState.value.isLocked)
        assertEquals(listOf(false), cacheCleaner.includeExternalScannerCacheCalls)

        viewModel.onAppForegrounded()
        assertTrue(viewModel.uiState.value.isLocked)

        val afterReplay = viewModel.uiState.value
        viewModel.onTrustedExternalActivityNotStarted()
        assertEquals(afterReplay, viewModel.uiState.value)
        assertEquals(listOf(false), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun `failed scanner start after the foreground consumed the marker still applies the skipped background`() =
        runTest(dispatcher) {
            val cacheCleaner = RecordingCacheCleaner()
            val viewModel = unlockedViewModel(cacheCleaner)

            viewModel.onTrustedExternalActivityStarted()
            viewModel.onAppBackgrounded()
            viewModel.onAppForegrounded()

            assertFalse(viewModel.uiState.value.isLocked)
            assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)

            viewModel.onTrustedExternalActivityNotStarted()

            assertTrue(viewModel.uiState.value.isLocked)
            assertTrue(viewModel.uiState.value.backgroundedSinceUnlock)
            assertEquals(listOf(true), cacheCleaner.includeExternalScannerCacheCalls)
        }

    @Test
    fun `replayed background is locked before a throwing cleaner fails`() = runTest(dispatcher) {
        val failure = IllegalStateException("synthetic cleanup failure")
        val cacheCleaner = RecordingCacheCleaner(failure)
        val viewModel = unlockedViewModel(cacheCleaner)

        viewModel.onTrustedExternalActivityStarted()
        viewModel.onAppBackgrounded()

        try {
            viewModel.onTrustedExternalActivityNotStarted()
            fail("The cleanup failure must propagate")
        } catch (thrown: IllegalStateException) {
            assertSame(failure, thrown)
        }

        assertTrue(viewModel.uiState.value.isLocked)
        assertEquals(listOf(true), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun `configuration change while armed records nothing to replay`() = runTest(dispatcher) {
        val cacheCleaner = RecordingCacheCleaner()
        val viewModel = unlockedViewModel(cacheCleaner)
        val before = viewModel.uiState.value

        viewModel.onTrustedExternalActivityStarted()
        viewModel.onAppBackgrounded(configurationChangeInProgress = true)
        viewModel.onTrustedExternalActivityNotStarted()

        assertEquals(before, viewModel.uiState.value)
        assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)

        viewModel.onAppBackgrounded()

        assertTrue(viewModel.uiState.value.isLocked)
        assertEquals(listOf(true), cacheCleaner.includeExternalScannerCacheCalls)
    }

    @Test
    fun `successful scanner start is unchanged and a new arm drops the earlier skipped background`() =
        runTest(dispatcher) {
            val cacheCleaner = RecordingCacheCleaner()
            val viewModel = unlockedViewModel(cacheCleaner)

            viewModel.onTrustedExternalActivityStarted()
            viewModel.onAppBackgrounded()
            viewModel.onAppForegrounded()

            assertFalse(viewModel.uiState.value.isLocked)
            assertFalse(viewModel.uiState.value.backgroundedSinceUnlock)
            assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)

            val before = viewModel.uiState.value
            viewModel.onTrustedExternalActivityStarted()
            viewModel.onTrustedExternalActivityNotStarted()

            assertEquals(before, viewModel.uiState.value)
            assertEquals(emptyList<Boolean>(), cacheCleaner.includeExternalScannerCacheCalls)
        }

    private fun TestScope.unlockedViewModel(cacheCleaner: RecordingCacheCleaner): AppLockViewModel {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 1)
        val repository: SettingsRepository = mock()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)
        val viewModel = AppLockViewModel(repository, cacheCleaner)
        appLockFlow.tryEmit(true)
        runCurrent()
        viewModel.onUnlockSucceeded()
        assertTrue(viewModel.uiState.value.appLockEnabled)
        assertFalse(viewModel.uiState.value.isLocked)
        assertTrue(viewModel.uiState.value.unlockedInThisProcess)
        return viewModel
    }

    private class RecordingCacheCleaner(
        private val failure: RuntimeException? = null
    ) : SensitiveOperationCacheCleaner {
        val includeExternalScannerCacheCalls = mutableListOf<Boolean>()

        override fun clearReadableCaches(
            includeExternalScannerCache: Boolean
        ): SensitiveOperationCacheCleanupResult {
            includeExternalScannerCacheCalls += includeExternalScannerCache
            failure?.let { throw it }
            return SensitiveOperationCacheCleanupResult(deletedFiles = 0, failedDeletes = 0)
        }
    }
}
