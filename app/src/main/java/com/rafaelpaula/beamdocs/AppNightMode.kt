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
     * Hands the mirrored mode to AppCompat.
     *
     * Call it from [android.app.Application.onCreate]. AppCompat resolves the night mode in
     * `attachBaseContext`, which runs before the activity's `onCreate`, and the window
     * background is taken from the theme right there: a mode handed over any later reaches the
     * resources but not the window that has already been painted.
     */
    fun applyPersisted(context: Context) {
        val target = persistedMode(context).toNightMode()
        if (AppCompatDelegate.getDefaultNightMode() != target) {
            AppCompatDelegate.setDefaultNightMode(target)
        }
    }

    /** The mirrored preference, or [ThemeMode.SYSTEM] until one has been recorded. */
    fun persistedMode(context: Context): ThemeMode {
        val stored = prefs(context).getString(KEY_THEME_MODE, null) ?: return ThemeMode.SYSTEM
        return runCatching { ThemeMode.valueOf(stored) }.getOrDefault(ThemeMode.SYSTEM)
    }

    /**
     * Records the current preference for the next process start. It deliberately does not apply
     * it: the running activity already recolors itself through Compose, and pushing the mode
     * into AppCompat here would restart the screen under the user.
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
