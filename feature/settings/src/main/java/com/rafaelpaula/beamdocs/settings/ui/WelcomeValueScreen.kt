package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeContinueBar
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeFeatureSectionCard
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeHero
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomePlanStatusPanel
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomePrivacyPanel
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeTrustChips
import com.rafaelpaula.beamdocs.settings.ui.welcome.welcomeFeatureSections
import kotlinx.coroutines.launch

enum class WelcomeValueMode {
    FirstRun,
    Settings
}

@Composable
fun WelcomeValueRoute(
    mode: WelcomeValueMode,
    onContinue: () -> Unit,
    onClose: () -> Unit,
    viewModel: WelcomeValueViewModel = hiltViewModel()
) {
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    WelcomeValueScreen(
        mode = mode,
        isPro = isPro,
        onContinue = {
            if (mode == WelcomeValueMode.FirstRun) {
                scope.launch {
                    viewModel.markWelcomeValueSeen()
                    onContinue()
                }
            } else {
                onContinue()
            }
        },
        onClose = onClose
    )
}

@Composable
internal fun WelcomeValueScreen(
    mode: WelcomeValueMode = WelcomeValueMode.FirstRun,
    isPro: Boolean = false,
    onContinue: () -> Unit,
    onClose: () -> Unit
) {
    val firstRun = mode == WelcomeValueMode.FirstRun
    val largeText = LocalDensity.current.fontScale >= 1.5f

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = BeamUi.space20,
                    end = BeamUi.space20,
                    top = if (firstRun) BeamUi.space32 else BeamUi.space12,
                    bottom = BeamUi.space24 + BeamUi.buttonHeight
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space24)
            ) {
                item {
                    WelcomeHero(
                        titleRes = if (firstRun) {
                            R.string.welcome_value_title
                        } else {
                            R.string.welcome_value_settings_title
                        },
                        onClose = onClose.takeIf { !firstRun }
                    )
                }
                item { WelcomeTrustChips() }
                item { WelcomePrivacyPanel() }
                items(welcomeFeatureSections()) { section ->
                    WelcomeFeatureSectionCard(section = section)
                }
                item { WelcomePlanStatusPanel(isPro = isPro) }
                item {
                    Spacer(Modifier.height(if (largeText) BeamUi.space48 else BeamUi.space24))
                }
            }

            WelcomeContinueBar(
                label = stringResource(
                    if (firstRun) {
                        R.string.welcome_value_cta_first_run
                    } else {
                        R.string.welcome_value_cta_settings
                    }
                ),
                onContinue = onContinue,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
