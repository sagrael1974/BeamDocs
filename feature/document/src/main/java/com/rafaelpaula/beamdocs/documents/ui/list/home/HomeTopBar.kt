package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeTopBar(
    summary: String?,
    onSearchClick: () -> Unit
) {
    BeamTopLevelHeader(
        titleContent = { BeamDocsWordmark() },
        subtitle = summary,
        action = {
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.size(BeamUi.minTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.search_documents_pro),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    )
}
