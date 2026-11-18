package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeBenefitList
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeContinueBar
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeDetailsToggle
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeFeatureSectionList
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomeHeader
import com.rafaelpaula.beamdocs.settings.ui.welcome.WelcomePlanComparison
import com.rafaelpaula.beamdocs.settings.ui.welcome.welcomeDetailsInitiallyExpanded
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
    var detailsExpanded by rememberSaveable(mode) {
        mutableStateOf(welcomeDetailsInitiallyExpanded(mode))
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        // The action sits below the list, not over it: however tall a wrapped label or a large font
        // makes the bar, the list ends where the bar begins and nothing can scroll behind it.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = BeamUi.space20,
                    end = BeamUi.space20,
                    top = if (firstRun) BeamUi.space32 else BeamUi.space12,
                    bottom = BeamUi.space24
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space24)
            ) {
                item(key = "header") {
                    WelcomeHeader(firstRun = firstRun, onClose = onClose)
                }
                item(key = "benefits") { WelcomeBenefitList() }
                item(key = "plans") { WelcomePlanComparison(isPro = isPro) }
                item(key = "details") {
                    WelcomeDetailsToggle(
                        expanded = detailsExpanded,
                        onToggle = { detailsExpanded = !detailsExpanded }
                    )
                }
                if (detailsExpanded) {
                    items(welcomeFeatureSections(), key = { it.titleRes }) { section ->
                        WelcomeFeatureSectionList(section = section)
                    }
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
                onContinue = onContinue
            )
        }
    }
}
