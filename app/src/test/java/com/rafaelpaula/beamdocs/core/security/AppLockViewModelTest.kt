package com.rafaelpaula.beamdocs.core.security

import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import kotlinx.coroutines.Dispatchers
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

        val viewModel = AppLockViewModel(repository)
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

        val viewModel = AppLockViewModel(repository)
        runCurrent()

        appLockFlow.emit(true)
        runCurrent()

        viewModel.onUnlockSucceeded(nowMillis = 1_000L)

        assertFalse(viewModel.uiState.value.isLocked)

        viewModel.onAppBackgrounded(nowMillis = 2_000L)

        assertTrue(viewModel.uiState.value.isLocked)
        assertEquals(2_000L, viewModel.uiState.value.lastBackgroundedAtMillis)
    }

    @Test
    fun backgroundDoesNotLockContentWhenAppLockIsDisabled() = runTest(dispatcher) {
        val appLockFlow = MutableSharedFlow<Boolean>(replay = 0)
        val repository: SettingsRepository = mock()
        whenever(repository.appLockEnabledFlow).thenReturn(appLockFlow)

        val viewModel = AppLockViewModel(repository)
        runCurrent()

        appLockFlow.emit(false)
        runCurrent()

        viewModel.onUnlockSucceeded(nowMillis = 1_000L)
        viewModel.onAppBackgrounded(nowMillis = 2_000L)

        assertFalse(viewModel.uiState.value.isLocked)
        assertEquals(null, viewModel.uiState.value.lastBackgroundedAtMillis)
    }
}
