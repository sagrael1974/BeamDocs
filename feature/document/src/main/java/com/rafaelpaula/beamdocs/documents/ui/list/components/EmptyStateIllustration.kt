package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.feature.document.R

internal enum class EmptyStateIllustrationKind {
    Scan, Folder, Favorites
}

/** Decorative illustrations; the adjacent title and description carry the meaning. */
@Composable
internal fun EmptyStateIllustration(
    kind: EmptyStateIllustrationKind,
    modifier: Modifier = Modifier
) {
    val resource = when (kind) {
        EmptyStateIllustrationKind.Scan -> R.drawable.empty_state_scan
        EmptyStateIllustrationKind.Folder -> R.drawable.empty_state_folder
        EmptyStateIllustrationKind.Favorites -> R.drawable.empty_state_favorites
    }
    Image(
        painter = painterResource(resource),
        contentDescription = null,
        modifier = modifier.size(BeamUi.emptyStateIllustrationSize)
    )
}
