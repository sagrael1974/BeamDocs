package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeValueScreen(
    mode: WelcomeValueMode = WelcomeValueMode.FirstRun,
    isPro: Boolean = false,
    onContinue: () -> Unit,
    onClose: () -> Unit
) {
    val colors = BeamColors.current
    val density = LocalDensity.current
    val largeText = density.fontScale >= 1.5f
    val ctaLabel = stringResource(
        if (mode == WelcomeValueMode.FirstRun) {
            R.string.welcome_value_cta_first_run
        } else {
            R.string.welcome_value_cta_settings
        }
    )
    var isContinuing by rememberSaveable { mutableStateOf(false) }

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
                    top = if (mode == WelcomeValueMode.Settings) BeamUi.space12 else BeamUi.space32,
                    bottom = BeamUi.space24 + BeamUi.buttonHeight
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space24)
            ) {
                item {
                    WelcomeHero(
                        mode = mode,
                        onClose = onClose.takeIf { mode == WelcomeValueMode.Settings }
                    )
                }
                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
                    ) {
                        WelcomeTrustChip(
                            icon = BeamIcons.Lock,
                            label = stringResource(R.string.welcome_value_chip_no_account)
                        )
                        WelcomeTrustChip(
                            icon = BeamIcons.Document,
                            label = stringResource(R.string.welcome_value_chip_local_device)
                        )
                        WelcomeTrustChip(
                            icon = BeamIcons.Backup,
                            label = stringResource(R.string.welcome_value_chip_encrypted_storage)
                        )
                    }
                }
                item {
                    WelcomePrivacyPanel()
                }
                items(welcomeFeatureSections()) { section ->
                    FeatureSection(section = section)
                }
                item {
                    PlanStatusPanel(isPro = isPro)
                }
                item {
                    Spacer(Modifier.height(if (largeText) BeamUi.space48 else BeamUi.space24))
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                color = MaterialTheme.colorScheme.background
            ) {
                Button(
                    onClick = {
                        if (!isContinuing) {
                            isContinuing = true
                            onContinue()
                        }
                    },
                    enabled = !isContinuing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(BeamUi.space20)
                        .heightIn(min = BeamUi.buttonHeight),
                    shape = RoundedCornerShape(BeamRadius.lg),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                        disabledContainerColor = colors.surfaceVar,
                        disabledContentColor = colors.textMuted
                    )
                ) {
                    if (isContinuing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(BeamUi.iconMd),
                            strokeWidth = 2.dp,
                            color = colors.textMuted
                        )
                    } else {
                        Text(
                            text = ctaLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeHero(
    mode: WelcomeValueMode,
    onClose: (() -> Unit)?
) {
    val colors = BeamColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space16),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            modifier = Modifier.size(BeamUi.space48),
            shape = RoundedCornerShape(BeamRadius.lg),
            color = colors.primaryCont
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = BeamIcons.Document,
                    contentDescription = null,
                    tint = colors.onPrimaryCont,
                    modifier = Modifier.size(BeamUi.iconLg)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(
                    if (mode == WelcomeValueMode.FirstRun) {
                        R.string.welcome_value_title
                    } else {
                        R.string.welcome_value_settings_title
                    }
                ),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.text,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.welcome_value_body),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSub
            )
        }
        if (onClose != null) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = BeamIcons.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = colors.textSub
                )
            }
        }
    }
}

@Composable
private fun WelcomeTrustChip(
    icon: ImageVector,
    label: String
) {
    val colors = BeamColors.current
    Surface(
        shape = RoundedCornerShape(BeamRadius.pill),
        color = colors.surfaceMuted,
        border = BorderStroke(BeamUi.borderHairline, colors.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSub,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSub,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun WelcomePrivacyPanel() {
    val colors = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.xl),
        color = colors.surface,
        border = BorderStroke(BeamUi.borderHairline, colors.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space16),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = BeamIcons.Lock,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(R.string.welcome_value_privacy_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.text,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.welcome_value_privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSub
                )
            }
        }
    }
}

@Composable
private fun FeatureSection(section: WelcomeFeatureSection) {
    val colors = BeamColors.current
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Text(
            text = stringResource(section.titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = colors.textMuted,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = BeamUi.space4)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(BeamRadius.lg),
            color = colors.surface,
            border = BorderStroke(BeamUi.borderHairline, colors.borderSoft)
        ) {
            Column {
                section.rows.forEachIndexed { index, row ->
                    FeatureRow(
                        row = row,
                        isLast = index == section.rows.lastIndex
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(
    row: WelcomeFeatureRow,
    isLast: Boolean
) {
    val colors = BeamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space10),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(row.labelRes),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
            modifier = Modifier.weight(1f),
            maxLines = 3,
            overflow = TextOverflow.Clip
        )
        PlanAvailability(
            label = stringResource(row.freeRes),
            available = row.freeAvailable,
            contentDescription = stringResource(
                if (row.freeAvailable) {
                    R.string.welcome_value_cd_available_free
                } else {
                    R.string.welcome_value_cd_limited_free
                }
            )
        )
        PlanAvailability(
            label = stringResource(row.proRes),
            available = row.proAvailable,
            contentDescription = stringResource(R.string.welcome_value_cd_available_pro)
        )
    }
}

@Composable
private fun PlanAvailability(
    label: String,
    available: Boolean,
    contentDescription: String
) {
    val colors = BeamColors.current
    val tint = if (available) colors.primary else colors.textMuted
    Row(
        modifier = Modifier.semantics {
            this.contentDescription = contentDescription
        },
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.Check,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSub,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun PlanStatusPanel(isPro: Boolean) {
    val colors = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = colors.secondaryCont,
        border = BorderStroke(BeamUi.borderHairline, colors.secondary.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space16),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                modifier = Modifier.size(BeamUi.space32),
                shape = CircleShape,
                color = colors.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = BeamIcons.Sparkle,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Text(
                    text = stringResource(
                        if (isPro) {
                            R.string.welcome_value_status_pro_title
                        } else {
                            R.string.welcome_value_status_free_title
                        }
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSecondaryCont,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(
                        if (isPro) {
                            R.string.welcome_value_status_pro_body
                        } else {
                            R.string.welcome_value_status_free_body
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSecondaryCont
                )
            }
        }
    }
}

private data class WelcomeFeatureSection(
    val titleRes: Int,
    val rows: List<WelcomeFeatureRow>
)

private data class WelcomeFeatureRow(
    val labelRes: Int,
    val freeRes: Int = R.string.welcome_value_plan_free_short,
    val proRes: Int = R.string.welcome_value_plan_pro_short,
    val freeAvailable: Boolean = true,
    val proAvailable: Boolean = true
)

private fun welcomeFeatureSections(): List<WelcomeFeatureSection> = listOf(
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_scan_pdf,
        rows = listOf(
            WelcomeFeatureRow(R.string.welcome_value_feature_scan_pdf),
            WelcomeFeatureRow(R.string.welcome_value_feature_import_pdf),
            WelcomeFeatureRow(R.string.welcome_value_feature_cleanup),
            WelcomeFeatureRow(R.string.welcome_value_feature_sign),
            WelcomeFeatureRow(R.string.welcome_value_feature_share_print)
        )
    ),
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_organization,
        rows = listOf(
            WelcomeFeatureRow(R.string.welcome_value_feature_local_ocr),
            WelcomeFeatureRow(R.string.welcome_value_feature_smart),
            WelcomeFeatureRow(R.string.welcome_value_feature_folders_search)
        )
    ),
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_privacy,
        rows = listOf(
            WelcomeFeatureRow(R.string.welcome_value_feature_local_processing),
            WelcomeFeatureRow(R.string.welcome_value_feature_encrypted_storage),
            WelcomeFeatureRow(R.string.welcome_value_feature_app_lock),
            WelcomeFeatureRow(R.string.welcome_value_feature_backup_restore)
        )
    ),
    WelcomeFeatureSection(
        titleRes = R.string.welcome_value_section_limit,
        rows = listOf(
            WelcomeFeatureRow(
                labelRes = R.string.welcome_value_feature_saved_documents,
                freeRes = R.string.welcome_value_limit_free,
                proRes = R.string.welcome_value_limit_pro,
                freeAvailable = false,
                proAvailable = true
            )
        )
    )
)
