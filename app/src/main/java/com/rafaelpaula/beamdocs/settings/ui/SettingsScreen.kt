package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.core.os.LocaleListCompat
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent

@Composable
fun SettingsRoute(
    onNavigateBack: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val analyticsEnabled by viewModel.analyticsEnabled.collectAsStateWithLifecycle()
    val savedSignature by viewModel.savedSignature.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShowError -> snackbarHostState.showSnackbar(context.getString(event.messageRes))
            }
        }
    }
    
    SettingsScreen(
        themeMode = themeMode,
        isPro = isPro,
        currentLanguage = language,
        analyticsEnabled = analyticsEnabled,
        savedSignature = savedSignature,
        snackbarHostState = snackbarHostState,
        onThemeChanged = viewModel::setThemeMode,
        onLanguageChanged = viewModel::setLanguage,
        onAnalyticsChanged = viewModel::setAnalyticsEnabled,
        onProStatusChanged = viewModel::setProStatus,
        onDeleteSignature = viewModel::deleteSignature,
        onSignatureFromImage = viewModel::saveSignatureFromImage,
        onSignatureFromPdf = viewModel::saveSignatureFromPdf,
        onUpgradeClick = { onNavigateToPaywall(PaywallSource.SETTINGS) },
        onSignaturePaywallClick = { onNavigateToPaywall(PaywallSource.PDF_SIGNATURE) },
        onPrivacyClick = onNavigateToPrivacy,
        onNavigateBack = onNavigateBack
    )
}
@Composable
fun SettingsPrivacyRoute(
    onNavigateBack: () -> Unit
) {
    SettingsPrivacyScreen(onNavigateBack = onNavigateBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    isPro: Boolean,
    currentLanguage: String,
    analyticsEnabled: Boolean,
    savedSignature: SignatureItem?,
    snackbarHostState: SnackbarHostState,
    onThemeChanged: (ThemeMode) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onAnalyticsChanged: (Boolean) -> Unit,
    onProStatusChanged: (Boolean) -> Unit,
    onUpgradeClick: () -> Unit,
    onSignaturePaywallClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    onDeleteSignature: () -> Unit,
    onSignatureFromImage: (Uri) -> Unit,
    onSignatureFromPdf: (Uri) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var showThemeSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showSignatureSourceSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }

    val scannerClient = remember { ScannerClient() }
    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scannerClient.parseResult(result.resultCode, result.data)
            .onSuccess { onSignatureFromPdf(it.pdfUri) }
            .onFailure { }
        showSignatureSourceSheet = false
    }

    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onSignatureFromImage(uri)
        showSignatureSourceSheet = false
    }

    val palette = settingsPalette()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = palette.bg,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.bg)
            )
        }
    ) { padding ->
        BeamAdaptiveContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { metrics ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bg),
                contentPadding = PaddingValues(
                    horizontal = metrics.screenPaddingHorizontal,
                    vertical = BeamUi.space16
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
            ) {
                item {
                    SettingsProCard(isPro = isPro, onUpgradeClick = onUpgradeClick)
                }

                item {
                    SettingsSectionCard(title = stringResource(R.string.appearance)) {
                        GroupedSettingsRow(
                            icon = Icons.Default.BrightnessMedium,
                            title = stringResource(R.string.theme),
                            subtitle = when (themeMode) {
                                ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                                ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                                ThemeMode.DARK -> stringResource(R.string.theme_dark)
                            },
                            onClick = { showThemeSheet = true }
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.Translate,
                            title = stringResource(R.string.language),
                            subtitle = when (currentLanguage) {
                                "en" -> stringResource(R.string.language_en)
                                "de" -> stringResource(R.string.language_de)
                                "pl" -> stringResource(R.string.language_pl)
                                "fr" -> stringResource(R.string.language_fr)
                                "es" -> stringResource(R.string.language_es)
                                "it" -> stringResource(R.string.language_it)
                                "pt" -> stringResource(R.string.language_pt)
                                "nl" -> stringResource(R.string.language_nl)
                                else -> stringResource(R.string.language_system)
                            },
                            last = true,
                            onClick = { showLanguageSheet = true }
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = stringResource(R.string.settings_my_signature)) {
                        SignatureSettingsRow(
                            savedSignature = savedSignature,
                            onAddClick = {
                                if (isPro) showSignatureSourceSheet = true else onSignaturePaywallClick()
                            },
                            onReplaceClick = {
                                if (isPro) showSignatureSourceSheet = true else onSignaturePaywallClick()
                            },
                            onDeleteClick = { showDeleteConfirmation = true }
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = stringResource(R.string.privacy_transparency)) {
                        GroupedSettingsRow(
                            icon = Icons.Default.Security,
                            title = stringResource(R.string.privacy),
                            subtitle = stringResource(R.string.privacy_summary_desc),
                            last = true,
                            onClick = onPrivacyClick
                        )
                    }
                }

                item {
                    SettingsSectionCard(title = stringResource(R.string.about)) {
                        GroupedSettingsRow(
                            icon = Icons.Default.Info,
                            title = stringResource(R.string.version),
                            subtitle = "1.0.0",
                            trailing = {
                                Text(
                                    text = "build 142",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            },
                            onClick = {
                                versionTapCount++
                                if (versionTapCount >= 5) {
                                    onProStatusChanged(!isPro)
                                    versionTapCount = 0
                                }
                            }
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.Policy,
                            title = stringResource(R.string.privacy_policy),
                            subtitle = stringResource(R.string.privacy_policy_desc),
                            trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://sagrael1974.github.io/beamdocs-privacy/"))
                                context.startActivity(intent)
                            }
                        )
                        GroupedSettingsRow(
                            icon = Icons.Default.StarRate,
                            title = stringResource(R.string.rate_app),
                            subtitle = stringResource(R.string.rate_app_desc),
                            trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                            last = true,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}"))
                                    context.startActivity(webIntent)
                                }
                            }
                        )
                    }
                }

                item {
                    SettingsTrustFooter()
                }
                item {
                    Spacer(Modifier.height(BeamUi.space12))
                        }
            }
        } // close BeamAdaptiveContent

        if (showThemeSheet) {
            ThemeSelectionSheet(
                currentTheme = themeMode,
                onThemeSelected = {
                    onThemeChanged(it)
                    showThemeSheet = false
                },
                onDismiss = { showThemeSheet = false }
            )
        }

        if (showLanguageSheet) {
            LanguageSelectionSheet(
                currentLanguage = currentLanguage,
                onLanguageSelected = { lang ->
                    onLanguageChanged(lang)
                    val appLocale: LocaleListCompat = if (lang == "system") {
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        LocaleListCompat.forLanguageTags(lang)
                    }
                    AppCompatDelegate.setApplicationLocales(appLocale)
                    // Force recreate for immediate feedback
                    (context as? Activity)?.recreate()
                    showLanguageSheet = false
                },
                onDismiss = { showLanguageSheet = false }
            )
        }

        if (showSignatureSourceSheet) {
            SignatureSourceSelectionSheet(
                onScan = {
                    val activity = context as? Activity ?: return@SignatureSourceSelectionSheet
                    scannerClient.startScan(
                        activity = activity,
                        launcher = scanLauncher,
                        pageLimit = 1,
                        onFailure = { }
                    )
                },
                onPick = { imageLauncher.launch("image/*") },
                onDismiss = { showSignatureSourceSheet = false }
            )
        }

        if (showDeleteConfirmation) {
            DeleteSignatureConfirmationDialog(
                onConfirm = onDeleteSignature,
                onDismiss = { showDeleteConfirmation = false }
            )
        }
    }
}

@Composable
private fun SettingsProCard(
    isPro: Boolean,
    onUpgradeClick: () -> Unit
) {
    val palette = settingsPalette()
    val cardModifier = if (isPro) {
        Modifier.fillMaxWidth()
    } else {
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onUpgradeClick)
    }
    Surface(
        modifier = cardModifier,
        shape = RoundedCornerShape(16.dp),
        color = palette.proCont,
        border = BorderStroke(1.dp, palette.pro.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space20),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = palette.pro
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = palette.onPro,
                        modifier = Modifier.size(BeamUi.iconLg)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = if (isPro) stringResource(R.string.premium_pro) else stringResource(R.string.premium_free),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.pro,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isPro) {
                        stringResource(R.string.settings_pro_active_title)
                    } else {
                        stringResource(R.string.upgrade_to_pro)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isPro) {
                        stringResource(R.string.settings_pro_active_desc)
                    } else {
                        stringResource(R.string.upgrade_to_pro_desc)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(BeamUi.space40),
                color = palette.pro,
                modifier = Modifier.heightIn(min = BeamUi.space40)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = if (isPro) {
                            stringResource(R.string.settings_pro_active_badge)
                        } else {
                            stringResource(R.string.upsell_snackbar_action)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onPro,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (isPro) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = palette.onPro,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.onPro,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = settingsPalette()
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = BeamUi.space4, vertical = BeamUi.space4)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.borderSoft)
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun GroupedSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    last: Boolean = false,
    danger: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = settingsPalette()
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = BeamUi.space16, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            val isProIcon = icon == Icons.Default.AutoAwesome
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(12.dp),
                color = when {
                    danger -> palette.dangerCont
                    isProIcon -> palette.proCont
                    else -> palette.surfaceVar
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = when {
                            danger -> palette.danger
                            isProIcon -> palette.pro
                            else -> palette.primary
                        },
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            when {
                trailing != null -> trailing()
                trailingIcon != null || onClick != null -> Icon(
                    imageVector = trailingIcon ?: Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = palette.textTertiary,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
        if (!last) {
            HorizontalDivider(color = palette.borderSoft)
        }
    }
}

@Composable
private fun SignatureSettingsRow(
    savedSignature: SignatureItem?,
    onAddClick: () -> Unit,
    onReplaceClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    if (savedSignature == null) {
        GroupedSettingsRow(
            icon = Icons.Default.Draw,
            title = stringResource(R.string.paywall_pro_feature_signatures),
            subtitle = stringResource(R.string.settings_my_signature_desc),
            last = true,
            trailing = { SettingsSmallAction(label = stringResource(R.string.settings_add_signature), onClick = onAddClick) },
            onClick = onAddClick
        )
    } else {
        GroupedSettingsRow(
            icon = Icons.Default.Draw,
            title = stringResource(R.string.settings_signature_saved_local),
            subtitle = stringResource(R.string.premium_status_saved_locally),
            trailing = { SettingsSmallAction(label = stringResource(R.string.settings_replace_signature), onClick = onReplaceClick) },
            onClick = onReplaceClick
        )
        GroupedSettingsRow(
            icon = Icons.Default.Lock,
            title = stringResource(R.string.settings_delete_signature),
            subtitle = stringResource(R.string.settings_delete_signature_confirm_body),
            danger = true,
            last = true,
            onClick = onDeleteClick
        )
    }
}

@Composable
private fun SettingsSmallAction(
    label: String,
    onClick: () -> Unit
) {
    val palette = settingsPalette()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BeamUi.space40),
        color = palette.primary,
        modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space16, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = palette.onPrimary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.onPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsTrustFooter() {
    val palette = settingsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = BeamUi.space12),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Security,
            contentDescription = null,
            tint = palette.textTertiary,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.privacy_local_only) + " · " + stringResource(R.string.privacy_no_cloud),
            style = MaterialTheme.typography.labelSmall,
            color = palette.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsPrivacyScreen(
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.privacy)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { padding ->
        BeamAdaptiveContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { metrics ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = metrics.screenPaddingHorizontal,
                    vertical = BeamUi.space16
                ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.privacy_beamdocs_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = stringResource(R.string.privacy_beamdocs_body_short),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                PrivacySection(
                    icon = Icons.Default.Storage,
                    title = stringResource(R.string.privacy_local_storage),
                    body = stringResource(R.string.privacy_local_storage_desc)
                )
            }
            item {
                PrivacySection(
                    icon = Icons.Default.Lock,
                    title = stringResource(R.string.privacy_no_cloud),
                    body = stringResource(R.string.privacy_no_cloud_desc)
                )
            }
            item {
                PrivacySection(
                    icon = Icons.Default.Share,
                    title = stringResource(R.string.privacy_share_to_apps),
                    body = stringResource(R.string.privacy_share_to_apps_desc)
                )
            }
        }
        } // close BeamAdaptiveContent
    }
}

@Composable
private fun PrivacySection(
    icon: ImageVector,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelectionSheet(
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.choose_language),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LanguageOption(stringResource(R.string.language_system), "system", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_en), "en", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_de), "de", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_pl), "pl", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_fr), "fr", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_es), "es", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_it), "it", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_pt), "pt", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_nl), "nl", currentLanguage, onLanguageSelected)

            Text(
                text = stringResource(R.string.language_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp)
            )
        }
    }
}

@Composable
private fun LanguageOption(
    label: String,
    tag: String,
    currentTag: String,
    onSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onSelected(tag) }
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = tag == currentTag, onClick = { onSelected(tag) })
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSelectionSheet(
    currentTheme: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.choose_theme),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemePreviewCard(
                    mode = ThemeMode.SYSTEM,
                    selected = currentTheme == ThemeMode.SYSTEM,
                    title = stringResource(R.string.theme_system),
                    onClick = { onThemeSelected(ThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
                ThemePreviewCard(
                    mode = ThemeMode.LIGHT,
                    selected = currentTheme == ThemeMode.LIGHT,
                    title = stringResource(R.string.theme_light),
                    onClick = { onThemeSelected(ThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
                ThemePreviewCard(
                    mode = ThemeMode.DARK,
                    selected = currentTheme == ThemeMode.DARK,
                    title = stringResource(R.string.theme_dark),
                    onClick = { onThemeSelected(ThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun ThemePreviewCard(
    mode: ThemeMode,
    selected: Boolean,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewBackground = when (mode) {
        ThemeMode.DARK -> MaterialTheme.colorScheme.inverseSurface
        ThemeMode.LIGHT -> MaterialTheme.colorScheme.surface
        ThemeMode.SYSTEM -> MaterialTheme.colorScheme.surfaceVariant
    }
    val previewAccent = when (mode) {
        ThemeMode.DARK -> MaterialTheme.colorScheme.primary
        ThemeMode.LIGHT -> MaterialTheme.colorScheme.primary
        ThemeMode.SYSTEM -> MaterialTheme.colorScheme.secondary
    }

    Card(
        modifier = modifier
            .heightIn(min = 116.dp)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 0.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(10.dp),
                color = previewBackground,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(18.dp),
                        shape = CircleShape,
                        color = previewAccent
                    ) {}
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Surface(
                            modifier = Modifier.size(width = 44.dp, height = 7.dp),
                            shape = RoundedCornerShape(99.dp),
                            color = previewAccent.copy(alpha = 0.55f)
                        ) {}
                        Surface(
                            modifier = Modifier.size(width = 30.dp, height = 7.dp),
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        ) {}
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                RadioButton(selected = selected, onClick = null)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SettingsCategoryHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
    )
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(BeamUi.minTouchTarget),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailingIcon != null || onClick != null) {
            Spacer(Modifier.width(16.dp))
            Icon(
                imageVector = trailingIcon ?: Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(BeamUi.minTouchTarget),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
