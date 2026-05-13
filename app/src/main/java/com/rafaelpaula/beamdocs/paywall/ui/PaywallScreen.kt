package com.rafaelpaula.beamdocs.paywall.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PaywallViewModel @Inject constructor(
    private val purchaseManager: PurchaseManager,
    private val analytics: com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
) : ViewModel() {

    val isPro: StateFlow<Boolean> = purchaseManager.isProUnlockedFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun unlockPro() {
        viewModelScope.launch {
            purchaseManager.setProStatus(true)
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

    LaunchedEffect(Unit) {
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
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF00F1115))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                IconButton(onClick = onCloseClick) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_paywall_close),
                        tint = Color.White.copy(alpha = 0.6f)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Header
            Text(
                text = stringResource(R.string.paywall_title),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    lineHeight = 42.sp
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))
            
            Text(
                text = stringResource(R.string.paywall_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )

            val contextFeatureRes = mapSourceToFeatureLabelRes(source)
            if (contextFeatureRes != null) {
                Spacer(Modifier.height(12.dp))
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = {
                        Text(
                            text = stringResource(
                                R.string.paywall_context_for_feature,
                                stringResource(contextFeatureRes)
                            ),
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                )
            }

            Spacer(Modifier.height(48.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlanCard(
                    title = "FREE",
                    subtitle = stringResource(R.string.paywall_free_limit),
                    features = listOf(
                        stringResource(R.string.paywall_free_feature_single_page),
                        stringResource(R.string.paywall_free_feature_basic_folders),
                        stringResource(R.string.paywall_free_feature_manual_review),
                        stringResource(R.string.paywall_free_feature_local_private)
                    ),
                    isPro = false,
                    modifier = Modifier.weight(1f)
                )

                PlanCard(
                    title = "PRO",
                    subtitle = stringResource(R.string.paywall_pro_unlimited),
                    features = listOf(
                        stringResource(R.string.paywall_pro_feature_multi_page),
                        stringResource(R.string.paywall_pro_feature_smart),
                        stringResource(R.string.paywall_pro_feature_signatures),
                        stringResource(R.string.paywall_pro_feature_unlimited_folders),
                        stringResource(R.string.paywall_pro_feature_search_sort)
                    ),
                    isPro = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(32.dp))

            BenefitItem(stringResource(R.string.paywall_benefit_multi))
            BenefitItem(stringResource(R.string.paywall_benefit_smart))
            BenefitItem(stringResource(R.string.paywall_benefit_fast))
            BenefitItem(stringResource(R.string.paywall_benefit_private))

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(48.dp))

            // CTA Button
            Button(
                onClick = onUnlockClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent
                ),
                contentPadding = PaddingValues(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF4F7CFF), Color(0xFF6A8DFF))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.paywall_cta),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Footer
            Text(
                text = stringResource(R.string.paywall_footer),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.5f),
                textAlign = TextAlign.Center
            )
            
            Spacer(Modifier.height(16.dp))
        }
    }
}

@StringRes
private fun mapSourceToFeatureLabelRes(source: String): Int? {
    return when (source) {
        PaywallSource.PDF_SIGNATURE -> R.string.paywall_pro_feature_signatures
        PaywallSource.ADVANCED_SORTING -> R.string.paywall_pro_feature_search_sort
        PaywallSource.SCAN_PAGE_LIMIT -> R.string.paywall_free_feature_single_page
        PaywallSource.FOLDER_LIMIT -> R.string.paywall_pro_feature_unlimited_folders
        PaywallSource.THIRD_SCAN_COMPLETED -> R.string.paywall_benefit_fast
        PaywallSource.SETTINGS -> R.string.upgrade_to_pro
        else -> null
    }
}

@Composable
private fun PlanCard(
    title: String,
    subtitle: String,
    features: List<String>,
    isPro: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (isPro) Color(0xFF4F7CFF) else Color.White.copy(alpha = 0.55f)
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(BeamUi.cardRadius),
        colors = CardDefaults.cardColors(
            containerColor = if (isPro) Color(0xFF4F7CFF).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f)
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (isPro) Color(0xFF4F7CFF).copy(alpha = 0.35f) else Color.White.copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.72f),
                lineHeight = 16.sp
            )

            Spacer(Modifier.height(2.dp))

            features.forEach { feature ->
                FeatureLine(
                    text = feature,
                    tint = accent
                )
            }
        }
    }
}

@Composable
private fun FeatureLine(
    text: String,
    tint: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.76f),
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun BenefitItem(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val icon = when {
            text.contains("Smart", ignoreCase = true) -> Icons.Default.AutoAwesome
            text.contains("folder", ignoreCase = true) || text.contains("Ordner", ignoreCase = true) -> Icons.Default.Folder
            text.contains("search", ignoreCase = true) || text.contains("sort", ignoreCase = true) -> Icons.Default.Search
            else -> Icons.Default.CheckCircle
        }
        Icon(
            icon,
            contentDescription = null,
            tint = Color(0xFF4F7CFF),
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Color.White)
    }
}
