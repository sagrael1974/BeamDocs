package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader

@Composable
internal fun HomeTopBar() {
    BeamTopLevelHeader(
        title = stringResource(R.string.bottom_nav_home),
        action = {
            BeamDocsWordmark()
        }
    )
}
