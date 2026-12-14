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
 * lists them (umlauts and accents included). `postscan-name-clear` T6 adds the name field's Clear
 * label.
 */
class PostScanStringsInstrumentedTest {

    private class Values(val scanTitle: String, val importTitle: String, val nameLabel: String, val nameClear: String)

    private val expected = mapOf(
        "en" to Values("Review scan", "Review document", "Name", "Clear name"),
        "pl" to Values("Sprawdź skan", "Sprawdź dokument", "Nazwa", "Wyczyść nazwę"),
        "de" to Values("Scan prüfen", "Dokument prüfen", "Name", "Name löschen"),
        "es" to Values("Revisar escaneo", "Revisar", "Nombre", "Borrar nombre"),
        "fr" to Values("Vérifier le scan", "Vérifier", "Nom", "Effacer le nom"),
        "it" to Values("Rivedi scansione", "Rivedi", "Nome", "Cancella nome"),
        "nl" to Values("Scan controleren", "Controleren", "Naam", "Naam wissen"),
        "pt" to Values("Revisar digitalização", "Revisar", "Nome", "Limpar nome")
    )

    @Test
    fun everyLocalePackagesTheScopeValues() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        expected.forEach { (tag, values) ->
            val configuration = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val context = base.createConfigurationContext(configuration)
            assertEquals("$tag scan title", values.scanTitle, context.getString(R.string.post_scan_review_scan_title))
            assertEquals("$tag import title", values.importTitle, context.getString(R.string.post_scan_review_short_title))
            assertEquals("$tag name label", values.nameLabel, context.getString(R.string.post_scan_name_label))
            assertEquals("$tag name clear", values.nameClear, context.getString(R.string.post_scan_name_clear))
        }
    }
}
