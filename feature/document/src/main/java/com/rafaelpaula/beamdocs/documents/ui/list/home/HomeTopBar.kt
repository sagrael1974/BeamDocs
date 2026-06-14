package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamRootHeader

@Composable
internal fun HomeTopBar(
    summary: String?,
    onImportClick: () -> Unit
) {
    BeamRootHeader(summary = summary) {
        IconButton(onClick = onImportClick) {
            Icon(
                imageVector = Icons.Default.UploadFile,
                contentDescription = stringResource(R.string.import_pdf),
            )
        }
    }
}
