package com.rafaelpaula.beamdocs.settings.ui.content

import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * "Ostatni zapis PDF" shows "date · text" for a finished save whose time is stored, and the text
 * alone without one (B1). The words of each outcome are pinned on devices (B1-AC3).
 */
class BackupLastOutcomeTimestampTest {
    @Test
    fun eachFinishedOutcome_withAStoredTime_isDated() {
        FINISHED.forEach { outcome ->
            assertEquals(
                "$outcome with a stored time",
                AT,
                pdfLastOutcomeTimestamp(BackupSettings(lastOutcome = outcome, lastOutcomeAt = AT))
            )
        }
    }

    @Test
    fun eachFinishedOutcome_withoutAStoredTime_standsAlone() {
        FINISHED.forEach { outcome ->
            assertNull("$outcome without a time", pdfLastOutcomeTimestamp(BackupSettings(lastOutcome = outcome, lastOutcomeAt = null)))
        }
    }

    @Test
    fun aSaveThatNeverRan_isNeverDated_evenWithAStaleTime() {
        assertNull(pdfLastOutcomeTimestamp(BackupSettings(lastOutcome = BackupLastOutcomeState.NEVER_RUN, lastOutcomeAt = AT)))
    }

    private companion object {
        const val AT = 1_766_150_700_000L
        val FINISHED = listOf(
            BackupLastOutcomeState.COMPLETED,
            BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
            BackupLastOutcomeState.FAILED
        )
    }
}
