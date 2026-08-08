package com.rafaelpaula.beamdocs.settings.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.BackupSettings
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundDark
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceAltDark
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.settings.ui.components.DeleteSignatureConfirmationDialog
import com.rafaelpaula.beamdocs.settings.ui.components.SignatureSourceSelectionSheet
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsPrivacyScreen(
    appLockEnabled: Boolean,
    snackbarHostState: SnackbarHostState,
    onAppLockChanged: (Boolean) -> Unit,
    onNavigateBack: () -> Unit
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.privacy)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(BeamIcons.Back, contentDescription = stringResource(R.string.cd_back))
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
            verticalArrangement = Arrangement.spacedBy(BeamUi.space20)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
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
                Column {
                    AppLockPrivacyRow(
                        enabled = appLockEnabled,
                        onCheckedChange = onAppLockChanged
                    )
                    PrivacySection(
                        icon = BeamIcons.Archive,
                        title = stringResource(R.string.privacy_local_storage),
                        body = stringResource(R.string.privacy_local_storage_desc)
                    )
                    PrivacySection(
                        icon = BeamIcons.Lock,
                        title = stringResource(R.string.privacy_no_cloud),
                        body = stringResource(R.string.privacy_no_cloud_desc)
                    )
                    PrivacySection(
                        icon = BeamIcons.Share,
                        title = stringResource(R.string.privacy_share_to_apps),
                        body = stringResource(R.string.privacy_share_to_apps_desc),
                        last = true
                    )
                }
            }
        }
        } // close BeamAdaptiveContent
    }
}

@Composable
private fun PrivacySection(
    icon: ImageVector,
    title: String,
    body: String,
    last: Boolean = false
) {
    GroupedSettingsRow(
        icon = icon,
        title = title,
        subtitle = body,
        forceExpandedText = true,
        last = last
    )
}

@Composable
private fun AppLockPrivacyRow(
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    GroupedSettingsRow(
        icon = if (enabled) BeamIcons.Lock else BeamIcons.Unlock,
        title = stringResource(R.string.app_lock_title),
        subtitle = stringResource(R.string.app_lock_desc),
        forceExpandedText = true,
        trailing = {
            Switch(
                checked = enabled,
                onCheckedChange = onCheckedChange
            )
        }
    )
}

internal fun Context.isDeviceCredentialAvailableForSettings(): Boolean =
    keyguardManagerForSettings()?.isDeviceSecure == true

internal fun Context.createAppLockCredentialIntentForSettings(): Intent? =
    keyguardManagerForSettings()?.createConfirmDeviceCredentialIntent(
        getString(R.string.app_lock_prompt_title),
        getString(R.string.app_lock_prompt_body)
    )

private fun Context.keyguardManagerForSettings(): KeyguardManager? =
    getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
