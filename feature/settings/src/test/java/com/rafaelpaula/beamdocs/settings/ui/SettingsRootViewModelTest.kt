package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProEntitlementDebugController
import com.rafaelpaula.beamdocs.core.platform.AppVersionInfo
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingSettings
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsHistory
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsPeriod
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRepository
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsSchema
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsSnapshot
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * The root Settings list: appearance and naming, the two privacy switches that live on it, and the
 * debug/QA Pro override. Every flow here is a preference read, so the test scheduler drains all of
 * them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRootViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: SettingsRepository
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var proEntitlementDebugController: ProEntitlementDebugController
    private lateinit var signatureRepository: SavedSignatureRepository
    private lateinit var shadowStatsRepository: SmartNamingShadowStatsRepository
    private lateinit var themeModeFlow: MutableStateFlow<ThemeMode>
    private lateinit var documentNamingModeFlow: MutableStateFlow<DocumentNamingMode>
    private lateinit var languageFlow: MutableStateFlow<String>
    private lateinit var proFlow: MutableStateFlow<Boolean>
    private lateinit var proOverrideEnabledFlow: MutableStateFlow<Boolean>
    private lateinit var appLockFlow: MutableStateFlow<Boolean>
    private lateinit var screenshotsAllowedFlow: MutableStateFlow<Boolean>
    private lateinit var savedSignatureFlow: MutableStateFlow<SignatureItem?>

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        themeModeFlow = MutableStateFlow(ThemeMode.SYSTEM)
        documentNamingModeFlow = MutableStateFlow(DocumentNamingMode.PRIVATE)
        languageFlow = MutableStateFlow("system")
        proFlow = MutableStateFlow(false)
        proOverrideEnabledFlow = MutableStateFlow(false)
        appLockFlow = MutableStateFlow(false)
        screenshotsAllowedFlow = MutableStateFlow(false)
        savedSignatureFlow = MutableStateFlow(null)
        repository = mock {
            on { themeModeFlow }.thenReturn(this@SettingsRootViewModelTest.themeModeFlow)
            on { languageFlow }.thenReturn(this@SettingsRootViewModelTest.languageFlow)
            on { analyticsEnabledFlow }.thenReturn(MutableStateFlow(false))
            on { appLockEnabledFlow }.thenReturn(this@SettingsRootViewModelTest.appLockFlow)
            on { screenshotsAllowedFlow }.thenReturn(this@SettingsRootViewModelTest.screenshotsAllowedFlow)
        }
        proAccessManager = mock {
            on { isProUnlockedFlow }.thenReturn(this@SettingsRootViewModelTest.proFlow)
        }
        proEntitlementDebugController = mock {
            on { isAvailable }.thenReturn(false)
            on { overrideEnabledFlow }.thenReturn(this@SettingsRootViewModelTest.proOverrideEnabledFlow)
        }
        signatureRepository = mock {
            on { savedSignatureFlow }.thenReturn(this@SettingsRootViewModelTest.savedSignatureFlow)
        }
        shadowStatsRepository = mock {
            on { historyFlow }.thenReturn(MutableStateFlow(emptyShadowStatsHistory()))
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `root settings state is split by owner area`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.generalSettingsState.collect() }
        backgroundScope.launch { viewModel.privacySettingsState.collect() }
        backgroundScope.launch { viewModel.debugProSettingsState.collect() }

        themeModeFlow.value = ThemeMode.DARK
        documentNamingModeFlow.value = DocumentNamingMode.DETAILED
        languageFlow.value = "pl"
        appLockFlow.value = true
        screenshotsAllowedFlow.value = true
        proFlow.value = true
        savedSignatureFlow.value = SignatureItem(ref = "signature-ref", createdAt = 42L)
        advanceUntilIdle()

        assertEquals(
            GeneralSettingsUiState(
                themeMode = ThemeMode.DARK,
                currentLanguage = "pl",
                documentNamingMode = DocumentNamingMode.DETAILED,
                // The root list needs the presence of a signature, not the signature itself.
                hasSavedSignature = true
            ),
            viewModel.generalSettingsState.value
        )
        assertEquals(
            PrivacySettingsUiState(appLockEnabled = true, screenshotsAllowed = true),
            viewModel.privacySettingsState.value
        )
        assertEquals(true, viewModel.debugProSettingsState.value.isPro)
    }

    @Test
    fun `root settings signature state does not decode the saved signature`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.generalSettingsState.collect() }

        savedSignatureFlow.value = SignatureItem(ref = "signature-ref", createdAt = 42L)
        advanceUntilIdle()

        assertEquals(true, viewModel.generalSettingsState.value.hasSavedSignature)
        // Entering Settings must not read the encrypted signature bytes just to render a subtitle.
        verify(signatureRepository, never()).loadSignatureBytes(any())
    }

    @Test
    fun `debug pro state reflects controller availability and override state`() = runTestWithDispatcher {
        whenever(proEntitlementDebugController.isAvailable).thenReturn(true)
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.debugProSettingsState.collect() }

        proFlow.value = true
        proOverrideEnabledFlow.value = true
        advanceUntilIdle()

        assertEquals(
            DebugProSettingsUiState(
                isPro = true,
                debugOverrideAvailable = true,
                debugOverrideEnabled = true
            ),
            viewModel.debugProSettingsState.value
        )
    }

    @Test
    fun `debug pro override toggle delegates to controller`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        viewModel.setDebugProOverrideEnabled(true)

        verify(proEntitlementDebugController).setOverrideEnabled(true)
    }

    @Test
    fun `screenshot permission state restores the persisted repository value`() = runTestWithDispatcher {
        screenshotsAllowedFlow.value = true
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.privacySettingsState.collect() }
        advanceUntilIdle()

        assertEquals(true, viewModel.privacySettingsState.value.screenshotsAllowed)
    }

    @Test
    fun `confirming screenshot permission delegates persistent enablement to repository`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        viewModel.setScreenshotsAllowed(true)
        advanceUntilIdle()

        verify(repository).setScreenshotsAllowed(true)
    }

    /**
     * App Lock is confirmed by the shell, which owns the credential dialog; what the ViewModel owes
     * is that a confirmed toggle is what persists, in either direction.
     */
    @Test
    fun `app lock toggle delegates persistence to the repository`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        viewModel.setAppLockEnabled(true)
        advanceUntilIdle()
        viewModel.setAppLockEnabled(false)
        advanceUntilIdle()

        verify(repository).setAppLockEnabled(true)
        verify(repository).setAppLockEnabled(false)
    }

    /**
     * M1-AC2: the theme row calls `onThemeChanged` = `setThemeMode` once per tap; one call writes the
     * repository exactly once, with that mode, and no other mode.
     */
    @Test
    fun `choosing a theme mode writes it to the repository exactly once`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        viewModel.setThemeMode(ThemeMode.LIGHT)
        advanceUntilIdle()

        verify(repository, times(1)).setThemeMode(ThemeMode.LIGHT)
        verify(repository, times(1)).setThemeMode(any())
    }

    @Test
    fun `app version comes from the injected build contract`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        assertEquals(fakeAppVersion, viewModel.appVersion)
    }

    private fun runTestWithDispatcher(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) =
        runTest(dispatcher, testBody = block)

    private val fakeAppVersion = AppVersionInfo(versionName = "9.9.9", versionCode = 4242)

    /** Root Settings only surfaces the diagnostic history; an empty period is enough here. */
    private fun emptyShadowStatsHistory(): SmartNamingShadowStatsHistory =
        SmartNamingShadowStatsHistory(
            current = SmartNamingShadowStatsPeriod(
                statsSchemaVersion = SmartNamingShadowStatsSchema.entries.last().version,
                schemaLabel = SmartNamingShadowStatsSchema.entries.last().label,
                collectionStartedAtEpochMillis = 0L,
                snapshot = SmartNamingShadowStatsSnapshot()
            )
        )

    private fun createViewModel(): SettingsRootViewModel =
        SettingsRootViewModel(
            repository = repository,
            namingSettings = FakeDocumentNamingSettings(documentNamingModeFlow),
            proAccessManager = proAccessManager,
            proEntitlementDebugController = proEntitlementDebugController,
            signatureRepository = signatureRepository,
            shadowStatsRepository = shadowStatsRepository,
            appVersion = fakeAppVersion,
        )

    private class FakeDocumentNamingSettings(
        override val documentNamingModeFlow: MutableStateFlow<DocumentNamingMode>
    ) : DocumentNamingSettings {
        override suspend fun setDocumentNamingMode(mode: DocumentNamingMode) {
            documentNamingModeFlow.value = mode
        }
    }
}
