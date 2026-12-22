package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.wholeWordRoleIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSubpage
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The top bar of the three Settings subpages (backup, privacy, signature), pinned on the screen
 * canvas: a round back target and the title (Options in B, P3). The title follows the folder name's
 * rule (Rafael 2026-12-22, „Jak nazwa folderu”): the largest of [subpageTitleRoles], `headlineLarge`
 * first, in which every word fits on one line; only a word too wide even for the last role may
 * break. It has no line limit: it wraps and the bar grows, with the back target centred on it.
 * Top-level destinations use `BeamTopLevelHeader` and its larger title, so the two title sizes mark
 * the two levels.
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
                    modifier = Modifier.size(BeamSubpage.backIcon),
                    tint = palette.iconPrimary
                )
            }
            SubpageTitle(title, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SubpageTitle(title: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val roles = subpageTitleRoles(MaterialTheme.typography)
        val measurer = rememberTextMeasurer()
        val available = constraints.maxWidth
        val index = remember(title, roles, available, measurer) {
            measurer.wholeWordRoleIndex(title, roles, available)
        }
        Text(
            text = title,
            style = roles[index],
            modifier = Modifier
                .fillMaxWidth()
                .semantics { heading() }
        )
    }
}

/** Existing roles of the theme, largest first: 26, 24, 22 and 19 sp in Redesign B. */
private fun subpageTitleRoles(typography: Typography): List<TextStyle> = listOf(
    typography.headlineLarge,
    typography.headlineMedium,
    typography.headlineSmall,
    typography.titleLarge
)
