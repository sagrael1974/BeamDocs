package com.rafaelpaula.beamdocs.ocr.data

import java.util.Locale

/** Resolves the persisted UI setting at the Android/data boundary before domain analysis. */
internal object DocumentNameLanguageResolver {

    fun resolve(configuredLanguage: String, systemLanguage: String = Locale.getDefault().language): String {
        val language = if (configuredLanguage.equals(SYSTEM_LANGUAGE, ignoreCase = true)) {
            systemLanguage
        } else {
            configuredLanguage
        }
        return Locale.forLanguageTag(language.replace('_', '-')).language.ifBlank { DEFAULT_LANGUAGE }
    }

    private const val SYSTEM_LANGUAGE = "system"
    private const val DEFAULT_LANGUAGE = "en"
}
