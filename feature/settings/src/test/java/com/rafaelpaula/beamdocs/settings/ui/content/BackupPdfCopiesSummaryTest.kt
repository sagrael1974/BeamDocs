package com.rafaelpaula.beamdocs.settings.ui.content

import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.privacy.PersistedSafPermissionToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The collapsed PDF-copies section must never read as "nothing to see" while a mirror is on,
 * waiting for its first copy, cut off from its folder, running or failing.
 */
class BackupPdfCopiesSummaryTest {
    @Test
    fun withoutAFolder_theAutomaticCopiesAskForOne_evenWhenSwitchedOn() {
        assertEquals(AutoCopiesStatus.NoFolder, autoCopiesStatus(BackupSettings(autoBackupEnabled = true)))
    }

    @Test
    fun aLostFolder_outranksTheSwitch_andSaysWhetherCopiesWereMeantToRun() {
        val lost = configured().copy(folderAccessState = BackupFolderAccessState.ACCESS_LOST)

        assertEquals(AutoCopiesStatus.AccessLostWhileOn, autoCopiesStatus(lost.copy(autoBackupEnabled = true)))
        assertEquals(AutoCopiesStatus.AccessLostWhileOff, autoCopiesStatus(lost.copy(autoBackupEnabled = false)))
    }

    /** A lost folder also outranks a pending first copy: nothing can be copied until it is chosen again. */
    @Test
    fun aLostFolder_outranksAPendingFirstCopy() {
        val lostAndPending = configured().copy(
            folderAccessState = BackupFolderAccessState.ACCESS_LOST,
            autoBackupEnabled = true,
            initialFullBackupCompleted = false
        )

        assertEquals(AutoCopiesStatus.AccessLostWhileOn, autoCopiesStatus(lostAndPending))
    }

    @Test
    fun aSwitchedOnMirrorWithoutItsFirstFullCopy_isNotReportedAsOn() {
        val pending = configured().copy(autoBackupEnabled = true, initialFullBackupCompleted = false)

        assertEquals(AutoCopiesStatus.InitialCopyPending, autoCopiesStatus(pending))
    }

    @Test
    fun aSwitchedOnMirrorWithItsFirstFullCopy_isOn() {
        assertEquals(AutoCopiesStatus.On, autoCopiesStatus(configured().copy(autoBackupEnabled = true)))
    }

    @Test
    fun aSwitchedOffMirror_isOff_whetherOrNotAFirstCopyRan() {
        assertEquals(AutoCopiesStatus.Off, autoCopiesStatus(configured()))
        assertEquals(AutoCopiesStatus.Off, autoCopiesStatus(configured().copy(initialFullBackupCompleted = false)))
    }

    @Test
    fun aRunningCopy_isShown_overThePreviousOutcome() {
        val failed = configured().copy(lastOutcome = BackupLastOutcomeState.FAILED)

        assertEquals(LastPdfCopyAttention.Running, pdfCopiesLastCopyAttention(failed, isBackupRunning = true))
    }

    @Test
    fun aFailedOrIncompleteLastCopy_isShown() {
        assertEquals(
            LastPdfCopyAttention.Failed,
            pdfCopiesLastCopyAttention(configured().copy(lastOutcome = BackupLastOutcomeState.FAILED), false)
        )
        assertEquals(
            LastPdfCopyAttention.CompletedWithIssues,
            pdfCopiesLastCopyAttention(
                configured().copy(lastOutcome = BackupLastOutcomeState.COMPLETED_WITH_ISSUES),
                false
            )
        )
    }

    @Test
    fun aCleanOrNeverRunLastCopy_isLeftToTheExpandedSection() {
        assertNull(pdfCopiesLastCopyAttention(configured(), isBackupRunning = false))
        assertNull(
            pdfCopiesLastCopyAttention(configured().copy(lastOutcome = BackupLastOutcomeState.COMPLETED), false)
        )
    }

    private fun configured() = BackupSettings(
        treeUri = PersistedSafPermissionToken.fromRawToken("content://tree/backup"),
        folderDisplayName = "Backup",
        folderAccessState = BackupFolderAccessState.AVAILABLE,
        initialFullBackupCompleted = true
    )
}
