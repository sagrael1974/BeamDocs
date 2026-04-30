package com.rafaelpaula.beamdocs.paywall.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.billing.PurchaseManager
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
        onUnlockClick = viewModel::unlockPro,
        onCloseClick = {
            viewModel.trackDismissed(source)
            onNavigateBack()
        }
    )
}

@Composable
fun PaywallScreen(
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
            // Close Button
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                IconButton(onClick = onCloseClick) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.6f))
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
                text = "Used by people scanning invoices, contracts & documents daily",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(48.dp))

            // Visual Comparison
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ComparisonItem(
                    title = "FREE",
                    subtitle = stringResource(R.string.paywall_free_limit),
                    icon = Icons.Default.Description,
                    isPro = false
                )

                Text("vs", style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.3f))

                ComparisonItem(
                    title = "PRO",
                    subtitle = stringResource(R.string.paywall_pro_unlimited),
                    icon = Icons.Default.Layers,
                    isPro = true
                )
            }

            Spacer(Modifier.height(56.dp))

            // Benefits
            BenefitItem(stringResource(R.string.paywall_benefit_multi))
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

@Composable
private fun ComparisonItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isPro: Boolean
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(
                    if (isPro) Color(0xFF4F7CFF).copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                    RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = if (isPro) Color(0xFF4F7CFF) else Color.White.copy(alpha = 0.4f)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = if (isPro) Color(0xFF4F7CFF) else Color.White)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.5f))
    }
}

@Composable
private fun BenefitItem(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF4F7CFF),
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Color.White)
    }
}
