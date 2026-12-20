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
import com.rafaelpaula.beamdocs.core.settings.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.core.settings.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import com.rafaelpaula.beamdocs.core.ui.R as CoreR
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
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
            BackupSettingsEvent.OpenBackupFolderPicker(BackupFolderSelectionIntent.CreateEncryptedBackup),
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

    // B2-AC1: outcomes of a pick made for "create backup".

    @Test
    fun `a saved pick for creating a backup opens the password dialog and shows no folder message`() =
        runTestWithDispatcher {
            val viewModel = createViewModel()
            val dialogStates = collectDialogStates(viewModel)
            val events = collectEvents(viewModel)
            advanceUntilIdle()

            pickForCreate(viewModel, pickedFolder())

            verify(repository).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), eq(false))
            assertEquals(1, dialogStates.dialogOpenings())
            assertEquals(emptyList<BackupSettingsEvent>(), events)
        }

    @Test
    fun `a refused grant for creating a backup shows the failure and a later pick opens the dialog once`() =
        runTestWithDispatcher {
            val viewModel = createViewModel()
            val dialogStates = collectDialogStates(viewModel)
            val events = collectEvents(viewModel)
            advanceUntilIdle()
            whenever(backupRepository.persistBackupFolderAccess(any<OperationalUri>(), any()))
                .thenReturn(BackupFolderGrant.Denied)

            viewModel.onBackupFolderPicked(pickedFolder(), 3, BackupFolderSelectionIntent.CreateEncryptedBackup)
            advanceUntilIdle()

            assertEquals(listOf(BackupSettingsEvent.ShowError(CoreR.string.backup_failed)), events)
            assertEquals(0, dialogStates.dialogOpenings())
            verify(repository, never()).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), any())

            pickForCreate(viewModel, pickedFolder())

            assertEquals(1, dialogStates.dialogOpenings())
            assertEquals(1, events.size)
        }

    @Test
    fun `a failed save for creating a backup shows the failure, opens nothing and never creates`() =
        runTestWithDispatcher {
            backupSettingsFlow.value = previousFolderLost()
            val viewModel = createViewModel()
            val dialogStates = collectDialogStates(viewModel)
            val events = collectEvents(viewModel)
            val destinations = recordDestinations()
            advanceUntilIdle()
            repository.stub {
                onBlocking { saveBackupFolder(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                    throw IllegalStateException("save failed")
                }
            }

            pickForCreate(viewModel, pickedFolder())

            assertEquals(listOf(BackupSettingsEvent.ShowError(CoreR.string.backup_failed)), events)
            assertEquals(0, dialogStates.dialogOpenings())
            // A create reaching the ViewModel anyway has no destination: it ends as without a pick.
            val password = "password123".toCharArray()
            viewModel.createEncryptedBackup(password, includeSavedSignature = false)
            advanceUntilIdle()
            assertEquals(BackupSettingsEvent.ShowError(CoreR.string.backup_folder_access_lost), events.last())
            assertTrue(password.all { it == Char(0) })
            assertEquals(emptyList<OperationalUri>(), destinations)

            repository.stub {
                onBlocking { saveBackupFolder(any(), any(), anyOrNull(), any()) } doSuspendableAnswer { Unit }
            }
            pickForCreate(viewModel, pickedFolder())

            assertEquals(1, dialogStates.dialogOpenings())
        }

    // B2-AC2: the create that follows writes to the folder of that pick, not to the lagging settings.

    @Test
    fun `the create after a pick writes to the picked folder while the settings still hold the previous one`() =
        runTestWithDispatcher {
            backupSettingsFlow.value = previousFolderLost()
            val viewModel = createViewModel()
            collectDialogStates(viewModel)
            val destinations = recordDestinations()
            advanceUntilIdle()
            val picked = pickedFolder()

            pickForCreate(viewModel, picked)

            // The lag exists here: the save ran, the ViewModel still sees the previous folder.
            verify(repository).saveBackupFolder(any<OperationalUri>(), any(), anyOrNull(), eq(false))
            assertEquals(previousFolderLost(), viewModel.backupSettings.value)
            assertTrue(viewModel.backupSettingsState.value.encryptedBackupState.isPasswordRequested)

            val password = "password123".toCharArray()
            viewModel.createEncryptedBackup(password, includeSavedSignature = false)
            advanceUntilIdle()

            assertEquals(1, destinations.size)
            assertSame(picked, destinations.single())
            assertTrue(password.all { it == Char(0) })
        }

    @Test
    fun `the picked destination is dropped on dismiss and after the create started`() = runTestWithDispatcher {
        backupSettingsFlow.value = previousFolderLost()
        val viewModel = createViewModel()
        collectDialogStates(viewModel)
        val events = collectEvents(viewModel)
        val destinations = recordDestinations()
        advanceUntilIdle()

        pickForCreate(viewModel, pickedFolder())
        viewModel.dismissEncryptedBackupPassword()
        val afterDismiss = "password123".toCharArray()
        viewModel.createEncryptedBackup(afterDismiss, includeSavedSignature = false)
        advanceUntilIdle()

        assertEquals(emptyList<OperationalUri>(), destinations)
        assertEquals(BackupSettingsEvent.ShowError(CoreR.string.backup_folder_access_lost), events.last())
        assertTrue(afterDismiss.all { it == Char(0) })

        val picked = pickedFolder()
        pickForCreate(viewModel, picked)
        viewModel.createEncryptedBackup("password123".toCharArray(), includeSavedSignature = false)
        advanceUntilIdle()
        val secondCreate = "password456".toCharArray()
        viewModel.createEncryptedBackup(secondCreate, includeSavedSignature = false)
        advanceUntilIdle()

        assertEquals(1, destinations.size)
        assertSame(picked, destinations.single())
        assertEquals(BackupSettingsEvent.ShowError(CoreR.string.backup_folder_access_lost), events.last())
        assertTrue(secondCreate.all { it == Char(0) })
    }

    @Test
    fun `a newer pick for creating a backup replaces the older destination, also when it is refused`() =
        runTestWithDispatcher {
            backupSettingsFlow.value = previousFolderLost()
            val viewModel = createViewModel()
            collectDialogStates(viewModel)
            val destinations = recordDestinations()
            advanceUntilIdle()
            val newer = pickedFolder()

            pickForCreate(viewModel, pickedFolder())
            pickForCreate(viewModel, newer)
            viewModel.createEncryptedBackup("password123".toCharArray(), includeSavedSignature = false)
            advanceUntilIdle()

            assertSame(newer, destinations.single())

            pickForCreate(viewModel, pickedFolder())
            whenever(backupRepository.persistBackupFolderAccess(any<OperationalUri>(), any()))
                .thenReturn(BackupFolderGrant.Denied)
            viewModel.onBackupFolderPicked(pickedFolder(), 3, BackupFolderSelectionIntent.CreateEncryptedBackup)
            advanceUntilIdle()
            val password = "password456".toCharArray()
            viewModel.createEncryptedBackup(password, includeSavedSignature = false)
            advanceUntilIdle()

            assertEquals(1, destinations.size)
            assertTrue(password.all { it == Char(0) })
        }

    @Test
    fun `a resume check of the previous folder answering after the pick leaves the new folder untouched`() =
        runTestWithDispatcher {
            mockStatic(android.net.Uri::class.java).use { uri ->
                uri.`when`<android.net.Uri> { android.net.Uri.parse(any()) }.thenReturn(mock<android.net.Uri>())
                backupSettingsFlow.value = previousFolderLost()
                val previousFolderAnswer = CompletableDeferred<Boolean>()
                backupRepository.stub {
                    onBlocking { validateBackupFolderAccess(any()) } doSuspendableAnswer {
                        previousFolderAnswer.await()
                    }
                }
                // The repository applies the save at once; only the ViewModel's collection lags.
                repository.stub {
                    onBlocking { saveBackupFolder(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                        backupSettingsFlow.value = newFolderSaved()
                    }
                }
                val viewModel = createViewModel()
                advanceUntilIdle()

                viewModel.refreshBackupFolderAccess()
                advanceUntilIdle()
                verify(backupRepository).validateBackupFolderAccess(any())
                pickForCreate(viewModel, pickedFolder())
                previousFolderAnswer.complete(false)
                advanceUntilIdle()

                verify(repository, never()).updateBackupFolderAccessState(any())
            }
        }

    /** The restore preview saves a folder that holds backups, so it guards the resume check as well. */
    @Test
    fun `a resume check of the previous folder answering after a restore pick saved a new folder changes nothing`() =
        runTestWithDispatcher {
            mockStatic(android.net.Uri::class.java).use { uri ->
                uri.`when`<android.net.Uri> { android.net.Uri.parse(any()) }.thenReturn(mock<android.net.Uri>())
                backupSettingsFlow.value = previousFolderLost()
                val previousFolderAnswer = CompletableDeferred<Boolean>()
                backupRepository.stub {
                    onBlocking { validateBackupFolderAccess(any()) } doSuspendableAnswer {
                        previousFolderAnswer.await()
                    }
                    onBlocking { previewAutoRestore(any()) } doReturn listOf(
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
                }
                repository.stub {
                    onBlocking { saveBackupFolder(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                        backupSettingsFlow.value = newFolderSaved()
                    }
                }
                val viewModel = createViewModel()
                advanceUntilIdle()

                viewModel.refreshBackupFolderAccess()
                advanceUntilIdle()
                verify(backupRepository).validateBackupFolderAccess(any())
                val folder = pickedFolder()
                grantFolderAccess(folder, displayName = "New")
                viewModel.onBackupFolderPicked(folder, 3, BackupFolderSelectionIntent.RestoreAuto)
                advanceUntilIdle()
                verify(repository).saveBackupFolder(any(), any(), anyOrNull(), any())
                previousFolderAnswer.complete(false)
                advanceUntilIdle()

                verify(repository, never()).updateBackupFolderAccessState(any())
            }
        }

    /** The dropped answer is not lost for good: the next resume checks the folder again. */
    @Test
    fun `a resume check dropped by a failed save is repeated by the next resume`() = runTestWithDispatcher {
        mockStatic(android.net.Uri::class.java).use { uri ->
            uri.`when`<android.net.Uri> { android.net.Uri.parse(any()) }.thenReturn(mock<android.net.Uri>())
            backupSettingsFlow.value = previousFolderLost()
            val firstAnswer = CompletableDeferred<Boolean>()
            backupRepository.stub {
                onBlocking { validateBackupFolderAccess(any()) } doSuspendableAnswer { firstAnswer.await() }
            }
            repository.stub {
                onBlocking { saveBackupFolder(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                    throw IllegalStateException("save failed")
                }
            }
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.refreshBackupFolderAccess()
            advanceUntilIdle()
            pickForCreate(viewModel, pickedFolder())
            firstAnswer.complete(true)
            advanceUntilIdle()
            verify(repository, never()).updateBackupFolderAccessState(any())

            viewModel.refreshBackupFolderAccess()
            advanceUntilIdle()

            verify(repository).updateBackupFolderAccessState(BackupFolderAccessState.AVAILABLE)
        }
    }

    private suspend fun TestScope.pickForCreate(viewModel: BackupSettingsViewModel, folder: OperationalUri) {
        grantFolderAccess(folder, displayName = "New")
        viewModel.onBackupFolderPicked(folder, 3, BackupFolderSelectionIntent.CreateEncryptedBackup)
        advanceUntilIdle()
    }

    private fun pickedFolder(): OperationalUri = OperationalUri.from(mock<android.net.Uri>())

    /** Every folder the archive was asked to land in; the archive itself is not written here. */
    private fun recordDestinations(): List<OperationalUri> {
        val destinations = mutableListOf<OperationalUri>()
        backupRepository.stub {
            onBlocking { createEncryptedBackup(any(), any(), any(), any()) } doSuspendableAnswer {
                destinations += it.getArgument<OperationalUri>(0)
                throw IllegalStateException("archive not written in this test")
            }
        }
        return destinations
    }

    private fun TestScope.collectDialogStates(viewModel: BackupSettingsViewModel): List<Boolean> {
        val states = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.backupSettingsState.collect { states += it.encryptedBackupState.isPasswordRequested }
        }
        return states
    }

    /** How often the password dialog went from closed to open. */
    private fun List<Boolean>.dialogOpenings(): Int =
        zipWithNext().count { (before, after) -> !before && after } + if (firstOrNull() == true) 1 else 0

    private fun previousFolderLost(): BackupSettings =
        availableSettings().copy(folderAccessState = BackupFolderAccessState.ACCESS_LOST)

    private fun newFolderSaved(): BackupSettings =
        BackupSettings(
            treeUri = PersistedSafPermissionToken.fromRawToken("content://new-backup"),
            folderDisplayName = "New",
            folderAccessState = BackupFolderAccessState.AVAILABLE
        )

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
        // Unconfined: advanceUntilIdle stops once only background work is left, so a confined
        // collector would not have received what was sent before the assertion runs.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }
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
