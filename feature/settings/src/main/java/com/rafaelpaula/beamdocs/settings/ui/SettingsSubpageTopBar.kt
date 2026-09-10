package com.rafaelpaula.beamdocs.settings.ui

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
 * The top bar of every Settings subpage: back arrow and title on the screen canvas.
 *
 * Each subpage used to build its own, and the privacy page kept the Material surface colour, so
 * one of the three bars stood out against the canvas the other two sat on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSubpageTopBar(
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
