package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProEntitlementDebugController
import com.rafaelpaula.beamdocs.core.platform.AppVersionInfo
import com.rafaelpaula.beamdocs.core.platform.backup.BackupFolderGrant
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentNamingMode
import com.rafaelpaula.beamdocs.settings.usecase.LoadSavedSignatureBitmapUseCase
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelBackupFlowTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: SettingsRepository
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var proEntitlementDebugController: ProEntitlementDebugController
    private lateinit var signatureRepository: SavedSignatureRepository
    private lateinit var backupRepository: BackupRepository
    private lateinit var enqueueAutoBackupCatchUp: EnqueueAutoBackupCatchUpUseCase
    private lateinit var backupSettingsFlow: MutableStateFlow<BackupSettings>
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
        backupSettingsFlow = MutableStateFlow(BackupSettings())
        proFlow = MutableStateFlow(false)
        proOverrideEnabledFlow = MutableStateFlow(false)
        appLockFlow = MutableStateFlow(false)
        screenshotsAllowedFlow = MutableStateFlow(false)
        savedSignatureFlow = MutableStateFlow(null)
        repository = mock {
            on { themeModeFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.themeModeFlow)
            on { documentNamingModeFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.documentNamingModeFlow)
            on { languageFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.languageFlow)
            on { backupSettingsFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.backupSettingsFlow)
            on { analyticsEnabledFlow }.thenReturn(MutableStateFlow(false))
            on { appLockEnabledFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.appLockFlow)
            on { screenshotsAllowedFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.screenshotsAllowedFlow)
        }
        proAccessManager = mock {
            on { isProUnlockedFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.proFlow)
        }
        proEntitlementDebugController = mock {
            on { isAvailable }.thenReturn(false)
            on { overrideEnabledFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.proOverrideEnabledFlow)
        }
        signatureRepository = mock {
            on { savedSignatureFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.savedSignatureFlow)
        }
        backupRepository = mock()
        enqueueAutoBackupCatchUp = mock()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `manual backup without folder emits picker event`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        viewModel.requestManualBackup()
        advanceUntilIdle()

        assertEquals(
            SettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.ManualBackup),
            viewModel.events.first()
        )
        verify(backupRepository, never()).runManualBackup(any<OperationalUri>())
    }

    @Test
    fun `auto enable without folder emits picker event`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        viewModel.requestAutoBackupToggle(true)
        advanceUntilIdle()

        assertEquals(
            SettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.AutoBackupEnable),
            viewModel.events.first()
        )
        verify(repository, never()).setAutoBackupEnabled(true)
    }

    @Test
    fun `auto toggle with available folder updates repository without picker`() = runTestWithDispatcher {
        backupSettingsFlow.value = availableSettings()
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.backupSettings.collect() }
        advanceUntilIdle()

        viewModel.requestAutoBackupToggle(true)
        advanceUntilIdle()

        verify(repository).setAutoBackupEnabled(true)
        verify(enqueueAutoBackupCatchUp).invoke()
    }

    @Test
    fun `change folder save failure keeps existing folder active`() = runTestWithDispatcher {
        backupSettingsFlow.value = availableSettings()
        whenever(
            repository.saveBackupFolder(
                uri = any<OperationalUri>(),
                persistableFlags = any(),
                folderDisplayName = anyOrNull(),
                releasePreviousPermission = any()
            )
        ).thenThrow(IllegalStateException("save failed"))
        val viewModel = createViewModel()
        val uri = OperationalUri.from(mock<android.net.Uri>())
        grantFolderAccess(uri, displayName = "New")

        viewModel.onBackupFolderPicked(
            uri = uri,
            pickerResultFlags = 3,
            intent = BackupFolderSelectionIntent.ChangeFolder
        )
        advanceUntilIdle()

        assertEquals(
            availableSettings(),
            backupSettingsFlow.value
        )
        assertEquals(
            SettingsEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.backup_change_folder_failed),
            viewModel.events.first()
        )
    }

    @Test
    fun `manual folder selected saves folder and starts backup`() = runTestWithDispatcher {
        whenever(backupRepository.runManualBackup(any<OperationalUri>())).thenReturn(
            BackupResult(exported = 1, skipped = 0, failed = 0)
        )
        val viewModel = createViewModel()
        val uri = OperationalUri.from(mock<android.net.Uri>())
        grantFolderAccess(uri, displayName = "Manual")

        viewModel.onBackupFolderPicked(
            uri = uri,
            pickerResultFlags = 3,
            intent = BackupFolderSelectionIntent.ManualBackup
        )
        advanceUntilIdle()

        verify(repository).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), any())
        verify(backupRepository).runManualBackup(any<OperationalUri>())
    }

    @Test
    fun `restore folder selection reuses shared folder and opens preview`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        val uri = OperationalUri.from(mock<android.net.Uri>())
        grantFolderAccess(uri, displayName = "BeamDocs backup")
        whenever(backupRepository.previewAutoRestore(any<OperationalUri>())).thenReturn(
            listOf(
                AutoRestorePreview(
                    selectedRef = TestAutoRestoreSelectedRef(
                        sourceLabel = "2026-06",
                        sourceType = RestoreBackupSourceType.AUTO,
                        manifestIdentity = "auto_manifest_2026-06.json",
                        backupUpdatedAt = 1000L,
                        entryCount = 0
                    ),
                    restorableCount = 1,
                    missingCount = 0,
                    invalidCount = 0,
                    conflictCount = 0,
                    folderNames = emptyList()
                )
            )
        )

        viewModel.onBackupFolderPicked(
            uri = uri,
            pickerResultFlags = 3,
            intent = BackupFolderSelectionIntent.RestoreAuto
        )
        advanceUntilIdle()

        verify(repository).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), any())
        verify(backupRepository).previewAutoRestore(any<OperationalUri>())
    }

    @Test
    fun `a denied SAF grant never touches the remembered folder`() = runTestWithDispatcher {
        backupSettingsFlow.value = availableSettings()
        val uri = OperationalUri.from(mock<android.net.Uri>())
        whenever(backupRepository.persistBackupFolderAccess(any<OperationalUri>(), any()))
            .thenReturn(BackupFolderGrant.Denied)
        val viewModel = createViewModel()

        viewModel.onBackupFolderPicked(
            uri = uri,
            pickerResultFlags = 3,
            intent = BackupFolderSelectionIntent.ChangeFolder
        )
        advanceUntilIdle()

        assertEquals(
            SettingsEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.backup_failed),
            viewModel.events.first()
        )
        verify(repository, never()).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), any())
    }

    @Test
    fun `encrypted backup without folder asks for one instead of the password`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        viewModel.requestEncryptedBackup()
        advanceUntilIdle()

        assertEquals(
            SettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.Neutral),
            viewModel.events.first()
        )
        assertEquals(false, viewModel.encryptedBackupState.value.isPasswordRequested)
    }

    @Test
    fun `a failed encrypted backup still records its own last-run status`() = runTestWithDispatcher {
        backupSettingsFlow.value = availableSettings()
        // The operation itself cannot run here: resolving the persisted folder token needs
        // Uri.parse, which is not available in a plain JVM unit test. The archive path is covered by
        // the :data:backup tests; what matters here is that a run that never produced a file still
        // leaves a status line, and does not touch the PDF-copy status.
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.backupSettings.collect() }
        advanceUntilIdle()

        viewModel.createEncryptedBackup("password123".toCharArray())
        advanceUntilIdle()

        // The PDF folder copies keep their own status line; the two must not overwrite each other.
        verify(repository).updateEncryptedBackupOutcome(
            outcome = BackupLastOutcomeState.FAILED,
            exportedCount = 0,
            skippedCount = 0,
            errorType = "CREATE_FAILED"
        )
        verify(repository, never()).updateBackupOutcome(any(), any(), any(), any(), anyOrNull(), any())
    }

    @Test
    fun `encrypted backup with lost folder access never starts and never keeps the password`() =
        runTestWithDispatcher {
            backupSettingsFlow.value = availableSettings().copy(
                folderAccessState = BackupFolderAccessState.ACCESS_LOST
            )
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.backupSettings.collect() }
            advanceUntilIdle()
            val password = "password123".toCharArray()

            viewModel.createEncryptedBackup(password)
            advanceUntilIdle()

            assertEquals(
                SettingsEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.backup_folder_access_lost),
                viewModel.events.first()
            )
            assertEquals("", String(password).trim(Char(0)))
            verify(backupRepository, never()).createEncryptedBackup(any<OperationalUri>(), any(), any())
        }

    @Test
    fun `settings route state is split by owner area`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.generalSettingsState.collect() }
        backgroundScope.launch { viewModel.backupSettingsState.collect() }
        backgroundScope.launch { viewModel.privacySettingsState.collect() }
        backgroundScope.launch { viewModel.signatureSettingsState.collect() }
        backgroundScope.launch { viewModel.debugProSettingsState.collect() }

        themeModeFlow.value = ThemeMode.DARK
        documentNamingModeFlow.value = DocumentNamingMode.DETAILED
        languageFlow.value = "pl"
        backupSettingsFlow.value = availableSettings()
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
        assertEquals(availableSettings(), viewModel.backupSettingsState.value.backupSettings)
        assertEquals(
            PrivacySettingsUiState(appLockEnabled = true, screenshotsAllowed = true),
            viewModel.privacySettingsState.value
        )
        // The signature area no longer carries a Pro gate (758801cd removed the free
        // feature gates); it owns the saved signature instead. Its pipeline runs on
        // Dispatchers.IO, so the test scheduler cannot drain it — await the emission on a
        // real dispatcher instead of reading the value after advanceUntilIdle().
        assertEquals(
            SignatureItem(ref = "signature-ref", createdAt = 42L),
            awaitSignatureState(viewModel).savedSignature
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

    @Test
    fun `app version comes from the injected build contract`() = runTestWithDispatcher {
        val viewModel = createViewModel()

        assertEquals(fakeAppVersion, viewModel.appVersion)
    }

    /**
     * [SettingsViewModel.signatureSettingsState] is produced with `flowOn(Dispatchers.IO)`, which
     * the test scheduler does not control. Waiting on real time keeps the assertion deterministic
     * without pinning the ViewModel to the test dispatcher.
     */
    private suspend fun awaitSignatureState(viewModel: SettingsViewModel): SignatureSettingsUiState =
        withContext(Dispatchers.Default) {
            withTimeout(5_000) {
                viewModel.signatureSettingsState.first { it.savedSignature != null }
            }
        }

    /** The SAF grant itself lives in `:data:backup`; here it is a precondition, not the subject. */
    private suspend fun grantFolderAccess(uri: OperationalUri, displayName: String?) {
        whenever(backupRepository.persistBackupFolderAccess(any<OperationalUri>(), any()))
            .thenReturn(
                BackupFolderGrant.Granted(
                    treeUri = uri,
                    persistedFlags = 3,
                    folderDisplayName = displayName
                )
            )
    }

    private fun runTestWithDispatcher(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) =
        runTest(dispatcher, testBody = block)

    private val fakeAppVersion = AppVersionInfo(versionName = "9.9.9", versionCode = 4242)

    private fun createViewModel(): SettingsViewModel =
        SettingsViewModel(
            repository = repository,
            proAccessManager = proAccessManager,
            proEntitlementDebugController = proEntitlementDebugController,
            signatureRepository = signatureRepository,
            backupRepository = backupRepository,
            enqueueAutoBackupCatchUp = enqueueAutoBackupCatchUp,
            loadSavedSignatureBitmap = LoadSavedSignatureBitmapUseCase(signatureRepository),
            appVersion = fakeAppVersion,
        )

    private fun availableSettings(): BackupSettings =
        BackupSettings(
            treeUri = PersistedSafPermissionToken.fromRawToken("content://backup"),
            folderDisplayName = "BeamDocs",
            folderAccessState = BackupFolderAccessState.AVAILABLE
        )

    private data class TestAutoRestoreSelectedRef(
        override val sourceLabel: String,
        override val sourceType: RestoreBackupSourceType,
        override val manifestIdentity: String,
        override val backupUpdatedAt: Long,
        override val entryCount: Int
    ) : AutoRestoreSelectedRef
}
