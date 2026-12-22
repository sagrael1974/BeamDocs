package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSubpage
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The top bar of the three Settings subpages (backup, privacy, signature), pinned on the screen
 * canvas: a round back target and the title in `headlineLarge` (Options in B, P3). The title has no
 * line limit: it wraps and the bar grows, with the back target centred on it. Top-level destinations
 * use `BeamTopLevelHeader` and its larger title, so the two title sizes mark the two levels.
 *
 * The bar is not a Material `TopAppBar`, whose height is fixed, but it keeps that bar's own window
 * insets: the status bar above it and the side insets in landscape.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeamSubpageTopBar(
    title: String,
    onNavigateBack: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { isTraversalGroup = true },
        color = MaterialTheme.colorScheme.background,
        contentColor = palette.text
    ) {
        Row(
            modifier = Modifier
                .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .fillMaxWidth()
                .heightIn(min = BeamSubpage.barMinHeight)
                .padding(start = BeamUi.space8, end = BeamUi.space16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space6)
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.size(BeamSubpage.backTarget)
            ) {
                Icon(
                    imageVector = BeamIcons.Back,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.iconPrimary
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() }
            )
        }
    }
}
