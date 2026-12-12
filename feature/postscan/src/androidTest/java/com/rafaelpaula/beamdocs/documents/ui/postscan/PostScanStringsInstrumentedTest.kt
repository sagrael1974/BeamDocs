package com.rafaelpaula.beamdocs.documents.ui.postscan

import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * P2-AC10 (F17): the packaged values of the two PostScan keys of `postscan-b-screen` and the kept
 * import title, read per locale through `createConfigurationContext`, exactly as scope section 3
 * lists them (umlauts and accents included).
 */
class PostScanStringsInstrumentedTest {

    private val expected = mapOf(
        "en" to Triple("Review scan", "Review document", "Name"),
        "pl" to Triple("Sprawdź skan", "Sprawdź dokument", "Nazwa"),
        "de" to Triple("Scan prüfen", "Dokument prüfen", "Name"),
        "es" to Triple("Revisar escaneo", "Revisar", "Nombre"),
        "fr" to Triple("Vérifier le scan", "Vérifier", "Nom"),
        "it" to Triple("Rivedi scansione", "Rivedi", "Nome"),
        "nl" to Triple("Scan controleren", "Controleren", "Naam"),
        "pt" to Triple("Revisar digitalização", "Revisar", "Nome")
    )

    @Test
    fun everyLocalePackagesTheScopeValues() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        expected.forEach { (tag, values) ->
            val configuration = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val context = base.createConfigurationContext(configuration)
            assertEquals("$tag scan title", values.first, context.getString(R.string.post_scan_review_scan_title))
            assertEquals("$tag import title", values.second, context.getString(R.string.post_scan_review_short_title))
            assertEquals("$tag name label", values.third, context.getString(R.string.post_scan_name_label))
        }
    }
}
