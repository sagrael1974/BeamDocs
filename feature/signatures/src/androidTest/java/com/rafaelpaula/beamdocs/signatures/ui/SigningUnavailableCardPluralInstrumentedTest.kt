package com.rafaelpaula.beamdocs.signatures.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The too-many-pages card names the page count in the word form its language needs. The expected
 * sentences are written out here, not read from resources, so a wrong plural form fails the test.
 * The card is only reachable above the signing limit (30), so 31 and 32 are the first two counts a
 * user can see; in Polish they take different forms.
 */
@RunWith(AndroidJUnit4::class)
class SigningUnavailableCardPluralInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var reason by mutableStateOf(SigningUnavailableReason.TooManyPages(actual = 31, limit = 30))

    @Test
    fun polishBodyDeclinesThePageCount() {
        setContent(Locale.forLanguageTag("pl"))

        showsBody(31, "Ten PDF ma 31 stron. Podpisywanie obsługuje do 30 stron. Oryginalny plik nie został zmieniony.")
        showsBody(32, "Ten PDF ma 32 strony. Podpisywanie obsługuje do 30 stron. Oryginalny plik nie został zmieniony.")
        showsBody(45, "Ten PDF ma 45 stron. Podpisywanie obsługuje do 30 stron. Oryginalny plik nie został zmieniony.")
    }

    @Test
    fun englishBodyKeepsItsSentence() {
        setContent(Locale.ENGLISH)
        showsBody(31, "This PDF has 31 pages. Signing supports up to 30 pages. The original file was not changed.")
    }

    @Test
    fun germanBodyKeepsItsSentence() {
        setContent(Locale.GERMAN)
        showsBody(32, "Diese PDF hat 32 Seiten. Signieren unterstützt bis zu 30 Seiten. Die Originaldatei wurde nicht geändert.")
    }

    private fun setContent(locale: Locale) {
        composeRule.setContent {
            ScannerAppTheme {
                val baseContext = LocalContext.current
                val context = remember(baseContext) { localizedContext(baseContext, locale) }
                CompositionLocalProvider(
                    LocalContext provides context,
                    LocalConfiguration provides context.resources.configuration,
                    LocalResources provides context.resources
                ) {
                    SigningUnavailableCard(reason = reason, onBack = {})
                }
            }
        }
    }

    private fun showsBody(pages: Int, expected: String) {
        composeRule.runOnIdle { reason = SigningUnavailableReason.TooManyPages(actual = pages, limit = 30) }
        composeRule.onNodeWithText(expected).assertExists()
    }
}
