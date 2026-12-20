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
 * B1-AC3: the Backup screen's status values on fixed data and a fixed time, in Polish, English,
 * German and French. The expected sentences are written out here, not read from resources, so a
 * wrong plural form, a plural picked by the wrong count or a lost date fails the test. The date is
 * the app's own formatter (`formatBackupTimestamp`), never a typed literal: JDK and API versions
 * format some locales differently. French no-break spaces are compared as spaces.
 *
 * In the backup line the form follows the saved documents, never the skipped ones. The PDF line
 * reads "date · text" when the time of a finished save is stored and the text alone when it is not;
 * a run in progress is never dated (BackupScreenB1InstrumentedTest, on the screen).
 */
@RunWith(AndroidJUnit4::class)
class BackupCountTextInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class Scene(val locale: Locale, val line: @Composable (BackupSettings) -> String)

    /** The expected texts of one language; [completed] is for 1, 2 and 5. */
    private class Pdf(
        val locale: Locale,
        val never: String,
        val completed: List<String>,
        val withIssues: String,
        val failed: String
    )

    private class Encrypted(
        val locale: Locale,
        val never: String,
        val saved: List<String>,
        val savedFourSkippedOne: String,
        val signatureNotIncluded: String,
        val failed: String
    )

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
    fun pdfStatusValuesUndatedAndDated() {
        PDF.forEach { expected ->
            show(Scene(expected.locale) { backupLastOutcomeText(it) })
            val tag = expected.locale.toLanguageTag()
            assertText("$tag never", expected.never, BackupSettings())
            assertText("$tag never with a stored time", expected.never, BackupSettings(lastOutcomeAt = AT))
            listOf(1, 2, 5).forEachIndexed { index, count ->
                val state = BackupSettings(lastOutcome = BackupLastOutcomeState.COMPLETED, lastExportedCount = count)
                assertText("$tag completed $count", expected.completed[index], state)
                assertText("$tag completed $count dated", "$AT_TEXT · ${expected.completed[index]}", state.copy(lastOutcomeAt = AT))
            }
            val issues = BackupSettings(
                lastOutcome = BackupLastOutcomeState.COMPLETED_WITH_ISSUES,
                lastExportedCount = BACKUP_EXPORTED,
                lastSkippedCount = BACKUP_SKIPPED,
                lastFailedCount = BACKUP_FAILED
            )
            assertText("$tag with issues", expected.withIssues, issues)
            assertText("$tag with issues dated", "$AT_TEXT · ${expected.withIssues}", issues.copy(lastOutcomeAt = AT))
            val failed = BackupSettings(lastOutcome = BackupLastOutcomeState.FAILED)
            assertText("$tag failed", expected.failed, failed)
            assertText("$tag failed dated", "$AT_TEXT · ${expected.failed}", failed.copy(lastOutcomeAt = AT))
        }
    }

    @Test
    fun backupStatusValuesFollowTheSavedDocumentCount() {
        ENCRYPTED.forEach { expected ->
            show(Scene(expected.locale) { encryptedBackupLastRunText(it) })
            val tag = expected.locale.toLanguageTag()
            assertText("$tag never", expected.never, BackupSettings())
            listOf(1, 2, 5).forEachIndexed { index, count ->
                assertText("$tag saved $count", expected.saved[index], encrypted(BackupLastOutcomeState.COMPLETED, count, 0))
            }
            assertText(
                "$tag saved 4 skipped 1",
                expected.savedFourSkippedOne,
                encrypted(BackupLastOutcomeState.COMPLETED_WITH_ISSUES, 4, 1)
            )
            assertText(
                "$tag signature not included",
                expected.signatureNotIncluded,
                encrypted(BackupLastOutcomeState.COMPLETED_WITH_ISSUES, 64, 0).copy(encryptedLastSignatureSkipped = true)
            )
            assertText("$tag failed", expected.failed, encrypted(BackupLastOutcomeState.FAILED, 0, 0))
        }
    }

    private fun encrypted(outcome: BackupLastOutcomeState, saved: Int, skipped: Int) = BackupSettings(
        encryptedLastOutcome = outcome,
        encryptedLastOutcomeAt = AT,
        encryptedLastExportedCount = saved,
        encryptedLastSkippedCount = skipped
    )

    private fun assertText(label: String, expected: String, state: BackupSettings) {
        assertEquals(label, expected.spaced(), textFor(state)?.spaced())
    }

    private fun String.spaced() = replace('\u00A0', ' ').replace('\u202F', ' ')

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

        val PDF = listOf(
            Pdf(
                POLISH, "Jeszcze nie zapisano", listOf("Zapisano 1 PDF", "Zapisano 2 PDF-y", "Zapisano 5 PDF-ów"),
                "Zapisano 12, pominięto 3, błędów 2", "Nieudana próba"
            ),
            Pdf(
                Locale.ENGLISH, "Not saved yet", listOf("Saved 1 PDF", "Saved 2 PDFs", "Saved 5 PDFs"),
                "Saved 12, skipped 3, failed 2", "Failed attempt"
            ),
            Pdf(
                Locale.GERMAN, "Noch nicht gespeichert",
                listOf("1 PDF gespeichert", "2 PDFs gespeichert", "5 PDFs gespeichert"),
                "12 gespeichert, 3 übersprungen, 2 fehlgeschlagen", "Fehlgeschlagener Versuch"
            ),
            Pdf(
                Locale.FRENCH, "Pas encore enregistré",
                listOf("1 PDF enregistré", "2 PDF enregistrés", "5 PDF enregistrés"),
                "12 enregistrés, 3 ignorés, 2 en échec", "Tentative échouée"
            )
        )

        val ENCRYPTED = listOf(
            Encrypted(
                POLISH, "Jeszcze nie utworzono",
                listOf("$AT_TEXT · 1 dokument", "$AT_TEXT · 2 dokumenty", "$AT_TEXT · 5 dokumentów"),
                "$AT_TEXT · 4 dokumenty, pominięte: 1",
                "$AT_TEXT · 64 dokumenty · bez zapisanego podpisu",
                "Nieudana próba · $AT_TEXT"
            ),
            Encrypted(
                Locale.ENGLISH, "Not created yet",
                listOf("$AT_TEXT · 1 document", "$AT_TEXT · 2 documents", "$AT_TEXT · 5 documents"),
                "$AT_TEXT · 4 documents, 1 skipped",
                "$AT_TEXT · 64 documents · without the saved signature",
                "Failed attempt · $AT_TEXT"
            ),
            Encrypted(
                Locale.GERMAN, "Noch nicht erstellt",
                listOf("$AT_TEXT · 1 Dokument", "$AT_TEXT · 2 Dokumente", "$AT_TEXT · 5 Dokumente"),
                "$AT_TEXT · 4 Dokumente, 1 übersprungen",
                "$AT_TEXT · 64 Dokumente · ohne gespeicherte Unterschrift",
                "Fehlgeschlagener Versuch · $AT_TEXT"
            ),
            Encrypted(
                Locale.FRENCH, "Pas encore créée",
                listOf("$AT_TEXT · 1 document", "$AT_TEXT · 2 documents", "$AT_TEXT · 5 documents"),
                "$AT_TEXT · 4 documents, ignorés : 1",
                "$AT_TEXT · 64 documents · sans la signature enregistrée",
                "Tentative échouée · $AT_TEXT"
            )
        )
    }
}
