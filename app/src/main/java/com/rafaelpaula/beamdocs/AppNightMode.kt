package com.rafaelpaula.beamdocs

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode

/**
 * Keeps AppCompat's night mode in step with the app's own theme preference.
 *
 * The window is painted from `Theme.BeamDocs` (a DayNight theme) before the first composition
 * runs, so on an activity recreate - a language change is one - it follows the *system* night
 * mode and flashes dark while the app preference says light. DataStore cannot answer before
 * that first frame, so the chosen mode is mirrored into a small synchronous preference file.
 *
 * DataStore stays the source of truth; this mirror only decides what the window is painted with.
 */
internal object AppNightMode {

    private const val PREFS_NAME = "beam_night_mode"
    private const val KEY_THEME_MODE = "theme_mode"

    /**
     * Reads the mirrored mode and hands it to AppCompat. Call before `super.onCreate`: applying
     * it once the activity is running would make AppCompat recreate it again.
     */
    fun applyPersisted(context: Context): ThemeMode {
        val stored = prefs(context).getString(KEY_THEME_MODE, null)
        val mode = stored?.let { name -> runCatching { ThemeMode.valueOf(name) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val target = mode.toNightMode()
        if (AppCompatDelegate.getDefaultNightMode() != target) {
            AppCompatDelegate.setDefaultNightMode(target)
        }
        return mode
    }

    /**
     * Records the current preference for the next activity creation. It deliberately does not
     * apply it: the running activity already recolors itself through Compose, and pushing the
     * mode into AppCompat here would restart the screen under the user.
     */
    fun remember(context: Context, mode: ThemeMode) {
        prefs(context)
            .edit()
            .putString(KEY_THEME_MODE, mode.name)
            .apply()
    }

    private fun ThemeMode.toNightMode(): Int = when (this) {
        ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
