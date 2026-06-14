package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.backup.data.BackupResult
import com.rafaelpaula.beamdocs.backup.data.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.data.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.data.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupWriter
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.backup.domain.PreviewAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.domain.RunAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.domain.RunEncryptedBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.RunEncryptedRestoreUseCase
import com.rafaelpaula.beamdocs.backup.domain.RunManualBackupUseCase
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.signatures.data.SignatureRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
    private lateinit var purchaseManager: PurchaseManager
    private lateinit var signatureRepository: SignatureRepository
    private lateinit var runManualBackup: RunManualBackupUseCase
    private lateinit var enqueueAutoBackupCatchUp: EnqueueAutoBackupCatchUpUseCase
    private lateinit var previewAutoRestoreUseCase: PreviewAutoRestoreUseCase
    private lateinit var runAutoRestoreUseCase: RunAutoRestoreUseCase
    private lateinit var runEncryptedBackupUseCase: RunEncryptedBackupUseCase
    private lateinit var runEncryptedRestoreUseCase: RunEncryptedRestoreUseCase
    private lateinit var externalPdfBackupWriter: ExternalPdfBackupWriter
    private lateinit var backupSettingsFlow: MutableStateFlow<BackupSettings>

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        backupSettingsFlow = MutableStateFlow(BackupSettings())
        repository = mock {
            on { themeModeFlow }.thenReturn(MutableStateFlow(ThemeMode.SYSTEM))
            on { languageFlow }.thenReturn(MutableStateFlow("system"))
            on { backupSettingsFlow }.thenReturn(this@SettingsViewModelBackupFlowTest.backupSettingsFlow)
            on { analyticsEnabledFlow }.thenReturn(MutableStateFlow(false))
        }
        purchaseManager = mock {
            on { isProUnlockedFlow }.thenReturn(MutableStateFlow(false))
        }
        signatureRepository = mock {
            on { savedSignatureFlow }.thenReturn(MutableStateFlow(null))
        }
        runManualBackup = mock()
        enqueueAutoBackupCatchUp = mock()
        previewAutoRestoreUseCase = mock()
        runAutoRestoreUseCase = mock()
        runEncryptedBackupUseCase = mock()
        runEncryptedRestoreUseCase = mock()
        externalPdfBackupWriter = mock()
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
        verify(runManualBackup, never()).invoke(any<OperationalUri>())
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
        val uri = mock<android.net.Uri>()

        viewModel.onBackupFolderSelected(
            uri = OperationalUri.from(uri),
            flags = 3,
            folderDisplayName = "New",
            intent = BackupFolderSelectionIntent.ChangeFolder
        )
        advanceUntilIdle()

        assertEquals(
            availableSettings(),
            backupSettingsFlow.value
        )
        assertEquals(
            SettingsEvent.ShowError(com.rafaelpaula.beamdocs.R.string.backup_change_folder_failed),
            viewModel.events.first()
        )
    }

    @Test
    fun `manual folder selected saves folder and starts backup`() = runTestWithDispatcher {
        whenever(runManualBackup.invoke(any<OperationalUri>())).thenReturn(BackupResult(exported = 1, skipped = 0, failed = 0))
        val viewModel = createViewModel()
        val uri = mock<android.net.Uri>()

        viewModel.onBackupFolderSelected(
            uri = OperationalUri.from(uri),
            flags = 3,
            folderDisplayName = "Manual",
            intent = BackupFolderSelectionIntent.ManualBackup
        )
        advanceUntilIdle()

        verify(repository).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), any())
        verify(runManualBackup).invoke(any<OperationalUri>())
    }

    @Test
    fun `restore folder with manifest saves selected folder for future backups`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        val uri = mock<android.net.Uri>()
        whenever(previewAutoRestoreUseCase.invoke(any<OperationalUri>())).thenReturn(
            listOf(
                AutoRestorePreview(
                    selectedRef = AutoRestoreSelectedRef(
                        sourceLabel = "2026-06",
                        sourceType = RestoreBackupSourceType.AUTO,
                        manifestIdentity = "auto_manifest_2026-06.json",
                        manifestUri = mock(),
                        sourceFolderUri = mock(),
                        backupUpdatedAt = 1000L,
                        entries = emptyList()
                    ),
                    restorableCount = 1,
                    missingCount = 0,
                    invalidCount = 0,
                    conflictCount = 0,
                    folderNames = emptyList()
                )
            )
        )

        viewModel.previewAutoRestore(OperationalUri.from(uri), flags = 3, folderDisplayName = "BeamDocs backup")
        advanceUntilIdle()

        verify(repository).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), any())
    }

    private fun runTestWithDispatcher(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) =
        runTest(dispatcher, testBody = block)

    private fun createViewModel(): SettingsViewModel =
        SettingsViewModel(
            repository = repository,
            purchaseManager = purchaseManager,
            signatureRepository = signatureRepository,
            runManualBackup = runManualBackup,
            enqueueAutoBackupCatchUp = enqueueAutoBackupCatchUp,
            previewAutoRestoreUseCase = previewAutoRestoreUseCase,
            runAutoRestoreUseCase = runAutoRestoreUseCase,
            runEncryptedBackupUseCase = runEncryptedBackupUseCase,
            runEncryptedRestoreUseCase = runEncryptedRestoreUseCase,
            externalPdfBackupWriter = externalPdfBackupWriter
        )

    private fun availableSettings(): BackupSettings =
        BackupSettings(
            treeUri = PersistedSafPermissionToken.fromRawToken("content://backup"),
            folderDisplayName = "BeamDocs",
            folderAccessState = BackupFolderAccessState.AVAILABLE
        )
}
