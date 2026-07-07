package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.components.BeamRootHeader

@Composable
internal fun HomeTopBar(
    documentCountLabel: String?
) {
    BeamRootHeader(documentCountLabel = documentCountLabel)
}
