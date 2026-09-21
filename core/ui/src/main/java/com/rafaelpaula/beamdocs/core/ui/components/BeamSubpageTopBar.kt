package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

/**
 * The top bar of a subpage: a small, pinned Material bar with the back arrow and the title on
 * the screen canvas. Top-level destinations use `BeamTopLevelHeader` and its large title; every
 * screen reached by drilling in uses this bar, so the two title sizes mark the two levels.
 *
 * It started as the Settings subpage bar: each subpage used to build its own, and the privacy
 * page kept the Material surface colour, so one bar stood out against the canvas the others sat
 * on. The reminders screen joined it on 2026-09-21.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeamSubpageTopBar(
    title: String,
    onNavigateBack: () -> Unit
) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(BeamIcons.Back, contentDescription = stringResource(R.string.cd_back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}
