package com.rafaelpaula.beamdocs.documents.ui.contract

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.util.Locale

/** [base] with the system font scale and language a test asks for, as the system would give them. */
internal fun shellBarContext(base: Context, fontScale: Float, language: String): Context {
    val configuration = Configuration(base.resources.configuration)
    configuration.fontScale = fontScale
    configuration.setLocale(Locale.forLanguageTag(language))
    return base.createConfigurationContext(configuration)
}

/**
 * The selection bar as the shell's slot draws it: in `BeamScreen.Shell` (the public
 * `BeamScreenTheme`, since `ShellTheme` is internal to `:app`), with the [fontScale] and
 * [language] of a configured context and its own [Density] (non-linear font scaling on API 34+),
 * at the bottom of a window laid out from the start edge.
 */
@Composable
internal fun ShellBarHost(
    fontScale: Float,
    language: String,
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val base = LocalContext.current
    val context = remember(base, fontScale, language) { shellBarContext(base, fontScale, language) }
    CompositionLocalProvider(
        LocalContext provides context,
        LocalConfiguration provides context.resources.configuration,
        LocalDensity provides Density(context)
    ) {
        ScannerAppTheme(themeMode = themeMode) {
            BeamScreenTheme(BeamScreen.Shell) {
                Box(
                    modifier = Modifier.fillMaxSize().wrapContentWidth(Alignment.Start, unbounded = true),
                    contentAlignment = Alignment.BottomStart
                ) {
                    content()
                }
            }
        }
    }
}

/** The text layout the node rendered with. */
internal fun SemanticsNode.renderedTextLayout(): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
    return results.single()
}
