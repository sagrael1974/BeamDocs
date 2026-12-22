package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamSubpageTopBar
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSubpage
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
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                item { PrivacyHeroCard() }
                item {
                    SettingsSectionCard {
                        PrivacyFactRow(
                            icon = BeamIcons.Archive,
                            title = stringResource(R.string.privacy_local_storage),
                            body = stringResource(R.string.privacy_local_storage_desc)
                        )
                        PrivacyFactRow(
                            icon = BeamIcons.Lock,
                            title = stringResource(R.string.privacy_no_cloud),
                            body = stringResource(R.string.privacy_no_cloud_desc)
                        )
                        PrivacyFactRow(
                            icon = BeamIcons.Share,
                            title = stringResource(R.string.privacy_share_to_apps),
                            body = stringResource(R.string.privacy_share_to_apps_desc),
                            last = true
                        )
                    }
                }
            }
        }
    }
}

/** The promise of the screen: a shield tile, the title and one sentence (Options in B, P3). Not a control. */
@Composable
private fun PrivacyHeroCard() {
    val palette = BeamColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = palette.privacyHeroContainer, shape = MaterialTheme.shapes.extraLarge)
            .padding(horizontal = BeamUi.space20, vertical = BeamSubpage.heroPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Box(
            modifier = Modifier
                .size(BeamSubpage.heroTile)
                .background(color = palette.privacyHeroTile, shape = MaterialTheme.shapes.large),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BeamIcons.Policy,
                contentDescription = null,
                tint = palette.onPrimaryCont,
                modifier = Modifier.size(BeamSubpage.heroTileIcon)
            )
        }
        Text(
            text = stringResource(R.string.privacy_beamdocs_title),
            style = MaterialTheme.typography.headlineLarge,
            color = palette.privacyHeroTitle,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = stringResource(R.string.privacy_beamdocs_body_short),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.privacyHeroBody
        )
    }
}

/** The shared row as content, not a control: no click, and TalkBack reads title and body as one node. */
@Composable
private fun PrivacyFactRow(
    icon: ImageVector,
    title: String,
    body: String,
    last: Boolean = false
) {
    Box(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        GroupedSettingsRow(icon = icon, title = title, subtitle = body, last = last)
    }
}
