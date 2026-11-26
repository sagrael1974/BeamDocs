package com.rafaelpaula.beamdocs.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.settings.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.settings.BackupSettings
import com.rafaelpaula.beamdocs.settings.ui.content.backupLastOutcomeText
import com.rafaelpaula.beamdocs.settings.ui.content.encryptedBackupLastRunText
import com.rafaelpaula.beamdocs.settings.ui.content.formatBackupTimestamp
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Backup screen's last-run lines name their counts in the word form each language needs. The
 * expected sentences are written out here, not read from resources, so a wrong plural form or a
 * plural picked by the wrong count fails the test.
 *
 * French takes the singular for 0, so its "one" text must still show the number. In the encrypted
 * line the form follows the saved documents, never the skipped ones: the cases pair 1 with 4 and 4
 * with 1 to tell the two counts apart.
 */
@RunWith(AndroidJUnit4::class)
class BackupCountTextInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class Scene(val locale: Locale, val line: @Composable (BackupSettings) -> String)

    private var scene by mutableStateOf<Scene?>(null)
    private var settings by mutableStateOf(BackupSettings())
    private var produced: String? = null

    @Before
    fun setUp() {
        composeRule.setContent {
            val current = scene ?: return@setContent
            key(current) {
                SettingsTestScene(locale = current.locale) { produced = current.line(settings) }
            }
        }
    }

    @Test
    fun pdfCopiesLineDeclinesTheCopiedCount() {
        expectPdfCopies(
            POLISH,
            0 to "Zakończono: skopiowano 0 PDF-ów",
            1 to "Zakończono: skopiowano 1 PDF",
            2 to "Zakończono: skopiowano 2 PDF-y",
            5 to "Zakończono: skopiowano 5 PDF-ów",
            22 to "Zakończono: skopiowano 22 PDF-y"
        )
    }

    @Test
    fun pdfCopiesLineInEnglishGermanAndFrench() {
        expectPdfCopies(Locale.ENGLISH, 0 to "Completed: 0 PDFs copied", 1 to "Completed: 1 PDF copied")
        expectPdfCopies(Locale.GERMAN, 1 to "Abgeschlossen: 1 PDF kopiert", 5 to "Abgeschlossen: 5 PDFs kopiert")
        expectPdfCopies(Locale.FRENCH, 0 to "Terminée : 0 PDF copié", 2 to "Terminée : 2 PDF copiés")
    }

    @Test
    fun encryptedLineDeclinesTheSavedDocumentCount() {
        expectEncrypted(
            POLISH,
            Triple(1, 0, "Ostatnia kopia: $AT_TEXT, 1 dokument."),
            Triple(2, 0, "Ostatnia kopia: $AT_TEXT, 2 dokumenty."),
            Triple(5, 0, "Ostatnia kopia: $AT_TEXT, 5 dokumentów."),
            Triple(1, 4, "Ostatnia kopia: $AT_TEXT, 1 dokument, pominięte: 4."),
            Triple(4, 1, "Ostatnia kopia: $AT_TEXT, 4 dokumenty, pominięte: 1.")
        )
    }

    @Test
    fun encryptedLineInEnglishAndGermanSaysOneDocument() {
        expectEncrypted(
            Locale.ENGLISH,
            Triple(1, 0, "Last backup: $AT_TEXT, 1 document."),
            Triple(1, 3, "Last backup: $AT_TEXT, 1 document, 3 skipped."),
            Triple(3, 1, "Last backup: $AT_TEXT, 3 documents, 1 skipped.")
        )
        expectEncrypted(
            Locale.GERMAN,
            Triple(1, 0, "Letzte Kopie: $AT_TEXT, 1 Dokument."),
            Triple(2, 1, "Letzte Kopie: $AT_TEXT, 2 Dokumente, 1 übersprungen.")
        )
    }

    private fun expectPdfCopies(locale: Locale, vararg cases: Pair<Int, String>) {
        show(Scene(locale) { backupLastOutcomeText(it) })
        cases.forEach { (copied, expected) ->
            val state = BackupSettings(lastOutcome = BackupLastOutcomeState.COMPLETED, lastExportedCount = copied)
            assertEquals("$locale, $copied copied", expected, textFor(state))
        }
    }

    private fun expectEncrypted(locale: Locale, vararg cases: Triple<Int, Int, String>) {
        show(Scene(locale) { encryptedBackupLastRunText(it) })
        cases.forEach { (saved, skipped, expected) ->
            val outcome = if (skipped > 0) {
                BackupLastOutcomeState.COMPLETED_WITH_ISSUES
            } else {
                BackupLastOutcomeState.COMPLETED
            }
            val state = BackupSettings(
                encryptedLastOutcome = outcome,
                encryptedLastOutcomeAt = AT,
                encryptedLastExportedCount = saved,
                encryptedLastSkippedCount = skipped
            )
            assertEquals("$locale, $saved saved, $skipped skipped", expected, textFor(state))
        }
    }

    private fun show(next: Scene) {
        composeRule.runOnIdle { scene = next }
    }

    /** A fresh [Scene] keys a new composition, so even a state equal to the last one is read again. */
    private fun textFor(state: BackupSettings): String? {
        composeRule.runOnIdle {
            produced = null
            settings = state
            scene = scene?.let { Scene(it.locale, it.line) }
        }
        return composeRule.runOnIdle { produced }
    }

    private companion object {
        val POLISH: Locale = Locale.forLanguageTag("pl")
        const val AT = 1_764_000_000_000L
        val AT_TEXT: String = formatBackupTimestamp(AT)
    }
}
