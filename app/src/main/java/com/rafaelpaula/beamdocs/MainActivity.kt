package com.rafaelpaula.beamdocs

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.core.navigation.NavGraph
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.migration.DocumentStorageMigrationScheduler
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var documentStorageMigrationScheduler: DocumentStorageMigrationScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        documentStorageMigrationScheduler.enqueue()
        
        // Sync locale with preferences before setting content
        lifecycleScope.launch {
            settingsRepository.languageFlow.collect { lang ->
                val currentLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
                val targetLocales = if (lang == "system") {
                    androidx.core.os.LocaleListCompat.getEmptyLocaleList()
                } else {
                    androidx.core.os.LocaleListCompat.forLanguageTags(lang)
                }
                
                if (currentLocales.toLanguageTags() != targetLocales.toLanguageTags()) {
                    androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(targetLocales)
                }
            }
        }

        setContent {
            val themeMode by settingsRepository.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
            
            ScannerAppTheme(themeMode = themeMode) {
                NavGraph()
            }
        }
    }
}
