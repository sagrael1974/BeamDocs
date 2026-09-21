package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamSubpageTopBar
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun SettingsPrivacyScreen(
    onNavigateBack: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BeamSubpageTopBar(
                title = stringResource(R.string.settings_privacy_security_section),
                onNavigateBack = onNavigateBack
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
                    start = metrics.screenPaddingHorizontal,
                    end = metrics.screenPaddingHorizontal,
                    top = BeamUi.space16,
                    bottom = metrics.adaptivePolicy.bottomBarContentPadding
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space20)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                        Text(
                            text = stringResource(R.string.privacy_beamdocs_title),
                            style = BeamType.sectionHeader
                        )
                        Text(
                            text = stringResource(R.string.privacy_beamdocs_body_short),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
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
                            body = stringResource(R.string.privacy_share_to_apps_desc)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacySection(
    icon: ImageVector,
    title: String,
    body: String
) {
    InformationalSettingsRow(
        icon = icon,
        title = title,
        body = body
    )
}
