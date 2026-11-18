package com.rafaelpaula.beamdocs.paywall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProUpgradeSource
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PaywallViewModel @Inject constructor(
    private val proAccessManager: ProAccessManager,
    private val analytics: com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
) : ViewModel() {

    val isPro: StateFlow<Boolean> = proAccessManager.isProUnlockedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun unlockPro() {
        viewModelScope.launch {
            proAccessManager.requestUpgrade(ProUpgradeSource.PAYWALL)
            analytics.trackPaywallClicked("paywall_screen")
        }
    }

    fun trackShown(source: String) {
        analytics.trackPaywallShown(source)
    }

    fun trackDismissed(source: String) {
        analytics.trackPaywallDismissed(source)
    }
}

@Composable
fun PaywallRoute(
    source: String,
    onNavigateBack: () -> Unit,
    viewModel: PaywallViewModel = hiltViewModel()
) {
    val isPro by viewModel.isPro.collectAsState()

    LaunchedEffect(source) {
        viewModel.trackShown(source)
    }

    LaunchedEffect(isPro) {
        if (isPro) {
            onNavigateBack()
        }
    }

    PaywallScreen(
        source = source,
        onUnlockClick = viewModel::unlockPro,
        onCloseClick = {
            viewModel.trackDismissed(source)
            onNavigateBack()
        }
    )
}

@Composable
fun PaywallScreen(
    source: String,
    onUnlockClick: () -> Unit,
    onCloseClick: () -> Unit
) {
    val content = paywallContentFor(source)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BeamSurface.background)
    ) {
        BeamAdaptiveContent { metrics ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = metrics.screenPaddingHorizontal)
            ) {
                PaywallTopBar(onCloseClick = onCloseClick)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = metrics.adaptivePolicy.bottomBarContentPadding),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space20)
                ) {
                    PaywallHero(content = content)
                    PaywallValueGrid(
                        benefits = content.benefits,
                        widthClass = metrics.widthClass
                    )
                    PaywallTrustBlock()
                    PaywallPlanComparison()
                }
                PaywallBottomBar(
                    ctaRes = content.ctaRes,
                    onUnlockClick = onUnlockClick,
                    allowExtraFooterLine = metrics.adaptivePolicy.isVeryLargeFontScale
                )
            }
        }
    }
}
