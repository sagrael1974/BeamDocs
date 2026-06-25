package com.rafaelpaula.beamdocs.paywall.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProUpgradeSource
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamIconButton
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSemanticColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi.WidthClass
import com.rafaelpaula.beamdocs.paywall.PaywallSource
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

@Composable
private fun PaywallTopBar(onCloseClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.paywall_pro_title),
            style = BeamType.cardTitle,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        BeamIconButton(
            imageVector = Icons.Default.Close,
            contentDescription = stringResource(R.string.cd_paywall_close),
            onClick = onCloseClick
        )
    }
}

@Composable
private fun PaywallHero(content: PaywallContent) {
    Card(
        colors = CardDefaults.cardColors(containerColor = BeamSurface.surface),
        shape = MaterialTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(defaultElevation = BeamElevation.raised),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space20),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            PaywallContextChip(labelRes = content.contextLabelRes)
            Text(
                text = stringResource(content.titleRes),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(content.bodyRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PaywallPurchaseNote()
        }
    }
}

@Composable
private fun PaywallContextChip(@StringRes labelRes: Int) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.space12,
                vertical = BeamUi.space8
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(labelRes),
                style = BeamType.chipLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaywallPurchaseNote() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = BeamSemanticColors.success,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.paywall_purchase_note),
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaywallValueGrid(
    benefits: List<PaywallBenefit>,
    widthClass: WidthClass
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12),
        maxItemsInEachRow = if (widthClass == WidthClass.Compact) 1 else 2
    ) {
        benefits.forEach { benefit ->
            PaywallValueCard(
                benefit = benefit,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = BeamUi.listRowMinHeight)
            )
        }
    }
}

@Composable
private fun PaywallValueCard(
    benefit: PaywallBenefit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = BeamSurface.surfaceRaised),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space16),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    imageVector = benefit.kind.icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(BeamUi.space8)
                        .size(BeamUi.iconMd)
                )
            }
            Spacer(Modifier.width(BeamUi.space12))
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(benefit.titleRes),
                    style = BeamType.cardTitle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(benefit.bodyRes),
                    style = BeamType.cardMeta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PaywallTrustBlock() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(R.string.paywall_trust_title),
                style = BeamType.cardTitle,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.paywall_trust_body),
                style = BeamType.cardMeta
            )
        }
    }
}

@Composable
private fun PaywallPlanComparison() {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
        Text(
            text = stringResource(R.string.paywall_compare_title),
            style = BeamType.sectionTitle,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
        PaywallPlanCard(
            titleRes = R.string.paywall_free_title,
            subtitleRes = R.string.paywall_free_limit,
            features = listOf(
                R.string.paywall_free_feature_single_page,
                R.string.paywall_free_feature_basic_folders,
                R.string.paywall_free_feature_manual_review,
                R.string.paywall_free_feature_pdf_import,
                R.string.paywall_free_feature_basic_ocr
            ),
            highlighted = false
        )
        PaywallPlanCard(
            titleRes = R.string.paywall_pro_title,
            subtitleRes = R.string.paywall_pro_unlimited,
            features = listOf(
                R.string.paywall_pro_feature_unlimited_scans,
                R.string.paywall_pro_feature_multi_page,
                R.string.paywall_pro_feature_unlimited_folders,
                R.string.paywall_pro_feature_signatures,
                R.string.paywall_pro_feature_smart,
                R.string.paywall_pro_feature_search_sort
            ),
            highlighted = true
        )
    }
}

@Composable
private fun PaywallPlanCard(
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    features: List<Int>,
    highlighted: Boolean
) {
    val palette = BeamColors.current
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        BeamSurface.surface
    }
    val contentColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(titleRes),
                    style = BeamType.cardTitle,
                    color = contentColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (highlighted) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = palette.primaryPressed,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Text(
                            text = stringResource(R.string.paywall_recommended),
                            style = BeamType.caption,
                            modifier = Modifier.padding(
                                horizontal = BeamUi.space8,
                                vertical = BeamUi.space4
                            )
                        )
                    }
                }
            }
            Text(
                text = stringResource(subtitleRes),
                style = BeamType.cardMeta,
                color = if (highlighted) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                features.forEach { featureRes ->
                    PaywallFeatureLine(
                        textRes = featureRes,
                        contentColor = contentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun PaywallFeatureLine(
    @StringRes textRes: Int,
    contentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(textRes),
            style = BeamType.cardMeta,
            color = contentColor
        )
    }
}

@Composable
private fun PaywallBottomBar(
    @StringRes ctaRes: Int,
    onUnlockClick: () -> Unit,
    allowExtraFooterLine: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BeamSurface.background,
        shadowElevation = BeamUi.stickyBottomElevation
    ) {
        Column(
            modifier = Modifier.padding(vertical = BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onUnlockClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.buttonHeight),
                shape = MaterialTheme.shapes.extraLarge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(ctaRes),
                    style = BeamType.buttonLabel,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(R.string.paywall_footer_v6),
                style = BeamType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = if (allowExtraFooterLine) 3 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private data class PaywallContent(
    @StringRes val contextLabelRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
    @StringRes val ctaRes: Int,
    val benefits: List<PaywallBenefit>
)

private data class PaywallBenefit(
    val kind: PaywallBenefitKind,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int
)

private enum class PaywallBenefitKind(val icon: ImageVector) {
    Scan(Icons.Default.Description),
    Smart(Icons.Default.AutoAwesome),
    Signature(Icons.Default.Draw),
    Search(Icons.Default.Search),
    Folders(Icons.Default.Folder),
    Privacy(Icons.Default.CheckCircle)
}

private fun paywallContentFor(source: String): PaywallContent {
    val defaultBenefits = listOf(
        PaywallBenefit(
            PaywallBenefitKind.Scan,
            R.string.paywall_value_unlimited_scans,
            R.string.paywall_value_unlimited_scans_body
        ),
        PaywallBenefit(
            PaywallBenefitKind.Smart,
            R.string.paywall_value_smart_organization,
            R.string.paywall_value_smart_organization_body
        ),
        PaywallBenefit(
            PaywallBenefitKind.Signature,
            R.string.paywall_value_pdf_signatures,
            R.string.paywall_value_pdf_signatures_body
        ),
        PaywallBenefit(
            PaywallBenefitKind.Search,
            R.string.paywall_value_text_search,
            R.string.paywall_value_text_search_body
        )
    )

    return when (source) {
        PaywallSource.SCAN_PAGE_LIMIT -> PaywallContent(
            contextLabelRes = R.string.paywall_context_scan_limit,
            titleRes = R.string.paywall_title_scan_limit,
            bodyRes = R.string.paywall_body_scan_limit,
            ctaRes = R.string.paywall_cta_unlock_scans,
            benefits = listOf(
                defaultBenefits[0],
                PaywallBenefit(
                    PaywallBenefitKind.Scan,
                    R.string.paywall_pro_feature_multi_page,
                    R.string.paywall_value_multi_page_body
                ),
                defaultBenefits[3],
                defaultBenefits[1]
            )
        )
        PaywallSource.PDF_SIGNATURE -> PaywallContent(
            contextLabelRes = R.string.paywall_context_signature,
            titleRes = R.string.paywall_title_signature,
            bodyRes = R.string.paywall_body_signature,
            ctaRes = R.string.paywall_cta_unlock_signatures,
            benefits = listOf(
                defaultBenefits[2],
                PaywallBenefit(
                    PaywallBenefitKind.Privacy,
                    R.string.paywall_value_local_private,
                    R.string.paywall_value_local_private_body
                ),
                defaultBenefits[0],
                defaultBenefits[3]
            )
        )
        PaywallSource.FOLDER_LIMIT -> PaywallContent(
            contextLabelRes = R.string.paywall_context_folder_limit,
            titleRes = R.string.paywall_title_folder_limit,
            bodyRes = R.string.paywall_body_folder_limit,
            ctaRes = R.string.paywall_cta_unlock_folders,
            benefits = listOf(
                PaywallBenefit(
                    PaywallBenefitKind.Folders,
                    R.string.paywall_pro_feature_unlimited_folders,
                    R.string.paywall_value_unlimited_folders_body
                ),
                defaultBenefits[1],
                defaultBenefits[3],
                defaultBenefits[0]
            )
        )
        PaywallSource.ADVANCED_SORTING -> PaywallContent(
            contextLabelRes = R.string.paywall_context_search,
            titleRes = R.string.paywall_title_search,
            bodyRes = R.string.paywall_body_search,
            ctaRes = R.string.paywall_cta_unlock_search,
            benefits = listOf(
                defaultBenefits[3],
                defaultBenefits[1],
                PaywallBenefit(
                    PaywallBenefitKind.Folders,
                    R.string.paywall_pro_feature_unlimited_folders,
                    R.string.paywall_value_unlimited_folders_body
                ),
                defaultBenefits[0]
            )
        )
        else -> PaywallContent(
            contextLabelRes = R.string.paywall_context_pro,
            titleRes = R.string.paywall_title_general,
            bodyRes = R.string.paywall_body_general,
            ctaRes = R.string.paywall_cta_unlock_pro,
            benefits = defaultBenefits
        )
    }
}
