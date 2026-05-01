package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.core.os.LocaleListCompat
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode

@Composable
fun SettingsRoute(
    onNavigateBack: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val analyticsEnabled by viewModel.analyticsEnabled.collectAsStateWithLifecycle()
    
    SettingsScreen(
        themeMode = themeMode,
        isPro = isPro,
        currentLanguage = language,
        analyticsEnabled = analyticsEnabled,
        onThemeChanged = viewModel::setThemeMode,
        onLanguageChanged = viewModel::setLanguage,
        onAnalyticsChanged = viewModel::setAnalyticsEnabled,
        onProStatusChanged = viewModel::setProStatus,
        onUpgradeClick = { onNavigateToPaywall("settings") },
        onNavigateBack = onNavigateBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    isPro: Boolean,
    currentLanguage: String,
    analyticsEnabled: Boolean,
    onThemeChanged: (ThemeMode) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onAnalyticsChanged: (Boolean) -> Unit,
    onProStatusChanged: (Boolean) -> Unit,
    onUpgradeClick: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            item {
                SettingsCategoryHeader(stringResource(R.string.appearance))
            }
            if (!isPro) {
                item {
                    Surface(
                        onClick = onUpgradeClick,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        SettingsItem(
                            icon = Icons.Default.StarRate,
                            title = stringResource(R.string.upgrade_to_pro),
                            subtitle = stringResource(R.string.paywall_benefit_multi),
                            onClick = null // Handled by Surface
                        )
                    }
                }
            }
            item {
                SettingsItem(
                    icon = Icons.Default.BrightnessMedium,
                    title = stringResource(R.string.theme),
                    subtitle = when (themeMode) {
                        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                        ThemeMode.DARK -> stringResource(R.string.theme_dark)
                    },
                    onClick = { showThemeDialog = true }
                )
            }
            item {
                SettingsItem(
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
                    onClick = { showLanguageDialog = true }
                )
            }
            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

            // About Section
            item {
                SettingsCategoryHeader(stringResource(R.string.about))
            }
            item {
                SettingsItem(
                    icon = Icons.Default.Info,
                    title = stringResource(R.string.version),
                    subtitle = "1.0.0",
                    onClick = {
                        versionTapCount++
                        if (versionTapCount >= 5) {
                            onProStatusChanged(!isPro)
                            versionTapCount = 0
                        }
                    }
                )
            }
            item {
                SettingsItem(
                    icon = Icons.Default.Policy,
                    title = stringResource(R.string.privacy_policy),
                    subtitle = stringResource(R.string.privacy_policy_desc),
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://sagrael1974.github.io/beamdocs-privacy/"))
                        context.startActivity(intent)
                    }
                )
            }
            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

            // Privacy & Transparency Section
            item {
                SettingsCategoryHeader(stringResource(R.string.privacy_transparency))
            }
            item {
                SettingsSwitchItem(
                    title = stringResource(R.string.privacy_analytics_opt_in),
                    subtitle = stringResource(R.string.privacy_analytics_opt_in_desc),
                    checked = analyticsEnabled,
                    onCheckedChange = onAnalyticsChanged
                )
            }
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.privacy_firebase_info),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            item {
                SettingsItem(
                    icon = Icons.Default.StarRate,
                    title = stringResource(R.string.premium_status),
                    subtitle = if (isPro) stringResource(R.string.premium_pro) else stringResource(R.string.premium_free),
                    onClick = null // Now handled by Easter Egg
                )
            }
            item {
                SettingsItem(
                    icon = Icons.Default.StarRate,
                    title = stringResource(R.string.rate_app),
                    subtitle = stringResource(R.string.rate_app_desc),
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

        if (showThemeDialog) {
            ThemeSelectionDialog(
                currentTheme = themeMode,
                onThemeSelected = {
                    onThemeChanged(it)
                    showThemeDialog = false
                },
                onDismiss = { showThemeDialog = false }
            )
        }

        if (showLanguageDialog) {
            LanguageDialog(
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
                    showLanguageDialog = false
                },
                onDismiss = { showLanguageDialog = false }
            )
        }
    }
}

@Composable
private fun LanguageDialog(
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_language)) },
        text = {
            Column {
                LanguageOption(stringResource(R.string.language_system), "system", currentLanguage, onLanguageSelected)
                LanguageOption(stringResource(R.string.language_en), "en", currentLanguage, onLanguageSelected)
                LanguageOption(stringResource(R.string.language_de), "de", currentLanguage, onLanguageSelected)
                LanguageOption(stringResource(R.string.language_pl), "pl", currentLanguage, onLanguageSelected)
                LanguageOption(stringResource(R.string.language_fr), "fr", currentLanguage, onLanguageSelected)
                LanguageOption(stringResource(R.string.language_es), "es", currentLanguage, onLanguageSelected)
                LanguageOption(stringResource(R.string.language_it), "it", currentLanguage, onLanguageSelected)
                LanguageOption(stringResource(R.string.language_pt), "pt", currentLanguage, onLanguageSelected)
                LanguageOption(stringResource(R.string.language_nl), "nl", currentLanguage, onLanguageSelected)
                
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.language_desc),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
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
            .clickable { onSelected(tag) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = tag == currentTag, onClick = { onSelected(tag) })
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun SettingsCategoryHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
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

@Composable
private fun ThemeSelectionDialog(
    currentTheme: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_theme)) },
        text = {
            Column {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = currentTheme == mode,
                                onClick = { onThemeSelected(mode) },
                                role = Role.RadioButton
                            )
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentTheme == mode,
                            onClick = null
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = when (mode) {
                                ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                                ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                                ThemeMode.DARK -> stringResource(R.string.theme_dark)
                            },
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
