package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * P3-AC6 (`podglad-b-favourite`): the packaged values of the two past-tense favourite messages, read per
 * locale through `createConfigurationContext`, exactly as scope section 3 lists them (German quotes included).
 */
class DetailFavoriteStringsInstrumentedTest {

    private val expected = mapOf(
        "en" to ("Marked as important" to "Removed from important"),
        "pl" to ("Oznaczono jako ważny" to "Usunięto z ważnych"),
        "de" to ("Als wichtig markiert" to "Aus „Wichtig“ entfernt"),
        "es" to ("Marcado como importante" to "Quitado de importantes"),
        "fr" to ("Marqué comme important" to "Retiré des importants"),
        "it" to ("Segnato come importante" to "Rimosso dagli importanti"),
        "nl" to ("Gemarkeerd als belangrijk" to "Verwijderd uit belangrijk"),
        "pt" to ("Marcado como importante" to "Removido dos importantes")
    )

    @Test
    fun everyLocalePackagesTheScopeValues() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        expected.forEach { (tag, values) ->
            val configuration = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val context = base.createConfigurationContext(configuration)
            assertEquals("$tag marked", values.first, context.getString(R.string.favorite_marked_message))
            assertEquals("$tag unmarked", values.second, context.getString(R.string.favorite_unmarked_message))
        }
    }
}
