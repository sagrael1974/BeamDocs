package com.rafaelpaula.beamdocs.settings.ui

import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.EnqueueAutoBackupCatchUpUseCase
import com.rafaelpaula.beamdocs.backup.domain.RestoreBackupSourceType
import com.rafaelpaula.beamdocs.core.platform.backup.BackupFolderGrant
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Backup folder bookkeeping, the manual PDF backup and the encrypted archive entry points, as seen
 * through the route-scoped ViewModel. The archive itself is covered in `:data:backup`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BackupSettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: SettingsRepository
    private lateinit var backupRepository: BackupRepository
    private lateinit var enqueueAutoBackupCatchUp: EnqueueAutoBackupCatchUpUseCase
    private lateinit var backupSettingsFlow: MutableStateFlow<BackupSettings>
    private val savedSignature = MutableStateFlow<SignatureItem?>(null)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        backupSettingsFlow = MutableStateFlow(BackupSettings())
        repository = mock {
            on { backupSettingsFlow }.thenReturn(this@BackupSettingsViewModelTest.backupSettingsFlow)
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
            BackupSettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.ManualBackup),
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
            BackupSettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.AutoBackupEnable),
            viewModel.events.first()
        )
        verify(repository, never()).setAutoBackupEnabled(any())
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
            BackupSettingsEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.backup_change_folder_failed),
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
    fun `a cancelled folder save shows no error`() = runTestWithDispatcher {
        repository.stub {
            onBlocking { saveBackupFolder(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                currentCoroutineContext().job.cancel()
                throw IllegalStateException("save failed")
            }
        }
        val viewModel = createViewModel()
        val events = collectEvents(viewModel)
        val uri = OperationalUri.from(mock<android.net.Uri>())
        grantFolderAccess(uri, displayName = "New")

        viewModel.onBackupFolderPicked(
            uri = uri,
            pickerResultFlags = 3,
            intent = BackupFolderSelectionIntent.ChangeFolder
        )
        advanceUntilIdle()

        assertEquals(emptyList<BackupSettingsEvent>(), events)
    }

    /** Only the run is cancelled here; the ViewModel lives on and must not look busy afterwards. */
    @Test
    fun `a cancelled manual backup records nothing and stops running`() = runTestWithDispatcher {
        backupRepository.stub {
            onBlocking { runManualBackup(any()) } doSuspendableAnswer {
                currentCoroutineContext().job.cancel()
                throw IllegalStateException("folder unreadable")
            }
        }
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.backupSettingsState.collect() }
        val events = collectEvents(viewModel)
        val uri = OperationalUri.from(mock<android.net.Uri>())
        grantFolderAccess(uri, displayName = "Manual")

        viewModel.onBackupFolderPicked(
            uri = uri,
            pickerResultFlags = 3,
            intent = BackupFolderSelectionIntent.ManualBackup
        )
        advanceUntilIdle()

        verify(repository, never()).updateBackupOutcome(any(), any(), any(), any(), anyOrNull(), any())
        assertEquals(
            listOf(BackupSettingsEvent.ShowMessage(com.rafaelpaula.beamdocs.core.ui.R.string.backup_folder_saved_backup_started)),
            events
        )
        assertFalse(viewModel.backupSettingsState.value.isBackupRunning)
    }

    /**
     * The older run's reset must not land after the newer run has started. Nobody collects events
     * here, so the older run's result message waits for room in the full event buffer.
     */
    @Test
    fun `an older manual backup still reporting leaves a newer one running`() = runTestWithDispatcher {
        mockStatic(android.net.Uri::class.java).use { uri ->
            uri.`when`<android.net.Uri> { android.net.Uri.parse(any()) }.thenReturn(mock<android.net.Uri>())
            backupSettingsFlow.value = availableSettings()
            var calls = 0
            backupRepository.stub {
                onBlocking { runManualBackup(any()) } doSuspendableAnswer {
                    calls++
                    if (calls == 1) BackupResult(exported = 1, skipped = 0, failed = 0) else awaitCancellation()
                }
            }
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.backupSettings.collect() }
            backgroundScope.launch { viewModel.backupSettingsState.collect() }
            advanceUntilIdle()
            repeat(EVENT_BUFFER_CAPACITY) { viewModel.requestChangeBackupFolder() }
            advanceUntilIdle()

            viewModel.runBackupNow()
            advanceUntilIdle()
            viewModel.runBackupNow()
            advanceUntilIdle()
            viewModel.events.first()
            advanceUntilIdle()

            assertTrue(viewModel.backupSettingsState.value.isBackupRunning)
        }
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
            BackupSettingsEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.backup_failed),
            viewModel.events.first()
        )
        verify(repository, never()).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), any())
    }

    @Test
    fun `encrypted backup without folder asks for one instead of the password`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.backupSettingsState.collect() }
        advanceUntilIdle()

        viewModel.requestEncryptedBackup()
        advanceUntilIdle()

        assertEquals(
            BackupSettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.Neutral),
            viewModel.events.first()
        )
        assertEquals(
            false,
            viewModel.backupSettingsState.value.encryptedBackupState.isPasswordRequested
        )
    }

    /** BK2c: the create dialog offers the switch only while a saved signature exists. */
    @Test
    fun `the create dialog offers the saved signature only while one exists`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.backupSettingsState.collect() }
        advanceUntilIdle()
        assertFalse(viewModel.backupSettingsState.value.encryptedBackupState.hasSavedSignature)

        savedSignature.value = SignatureItem(ref = "signature", createdAt = 1L)
        advanceUntilIdle()
        assertTrue(viewModel.backupSettingsState.value.encryptedBackupState.hasSavedSignature)

        savedSignature.value = null
        advanceUntilIdle()
        assertFalse(viewModel.backupSettingsState.value.encryptedBackupState.hasSavedSignature)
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

        viewModel.createEncryptedBackup("password123".toCharArray(), includeSavedSignature = false)
        advanceUntilIdle()

        // The PDF folder copies keep their own status line; the two must not overwrite each other.
        verify(repository).updateEncryptedBackupOutcome(
            outcome = BackupLastOutcomeState.FAILED,
            exportedCount = 0,
            skippedCount = 0,
            signatureSkipped = false,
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

            viewModel.createEncryptedBackup(password, includeSavedSignature = false)
            advanceUntilIdle()

            assertEquals(
                BackupSettingsEvent.ShowError(com.rafaelpaula.beamdocs.core.ui.R.string.backup_folder_access_lost),
                viewModel.events.first()
            )
            assertEquals("", String(password).trim(Char(0)))
            verify(backupRepository, never()).createEncryptedBackup(any<OperationalUri>(), any(), any(), any())
        }

    /**
     * Resuming with nothing remembered must not touch the stored state.
     *
     * Both decisions this method makes live in `BackupFolderSelectionPolicy` and are asserted on
     * plain data in its own test. What stays uncovered anywhere is the step in between: handing
     * the token to the repository goes through `asOperationalUri`, which calls `Uri.parse`, and
     * this module deliberately does not return default values for unmocked Android APIs.
     */
    @Test
    fun `refresh without a remembered folder checks nothing`() = runTestWithDispatcher {
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.backupSettings.collect() }
        advanceUntilIdle()

        viewModel.refreshBackupFolderAccess()
        advanceUntilIdle()

        verify(backupRepository, never()).validateBackupFolderAccess(any<OperationalUri>())
        verify(repository, never()).updateBackupFolderAccessState(any())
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

    private fun TestScope.collectEvents(viewModel: BackupSettingsViewModel): List<BackupSettingsEvent> {
        val events = mutableListOf<BackupSettingsEvent>()
        backgroundScope.launch { viewModel.events.collect { events += it } }
        return events
    }

    private fun runTestWithDispatcher(block: suspend kotlinx.coroutines.test.TestScope.() -> Unit) =
        runTest(dispatcher, testBody = block)

    private fun createViewModel(): BackupSettingsViewModel =
        BackupSettingsViewModel(
            repository = repository,
            backupRepository = backupRepository,
            enqueueAutoBackupCatchUp = enqueueAutoBackupCatchUp,
            savedSignatureRepository = mock<SavedSignatureRepository> {
                on { savedSignatureFlow }.thenReturn(savedSignature)
            },
        )

    private fun availableSettings(): BackupSettings =
        BackupSettings(
            treeUri = PersistedSafPermissionToken.fromRawToken("content://backup"),
            folderDisplayName = "BeamDocs",
            folderAccessState = BackupFolderAccessState.AVAILABLE
        )

    private companion object {
        /** `Channel.BUFFERED`, the capacity of the ViewModel's event channel. */
        const val EVENT_BUFFER_CAPACITY = 64
    }

    private data class TestAutoRestoreSelectedRef(
        override val sourceLabel: String,
        override val sourceType: RestoreBackupSourceType,
        override val manifestIdentity: String,
        override val backupUpdatedAt: Long,
        override val entryCount: Int
    ) : AutoRestoreSelectedRef
}
