package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun TopActionPill(
    showImport: Boolean,
    importPdfEnabled: Boolean,
    onImportPdfClick: () -> Unit,
    searchContentDescription: String,
    onSearchClick: () -> Unit
) {
    val palette = BeamColors.current
    val iconColor = palette.textSub
    val disabledIconColor = iconColor.copy(alpha = BeamStateAlpha.DisabledContent)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(BeamRadius.pill))
            .background(if (palette.isDark) palette.surfaceMuted else palette.surfaceHigh)
            .padding(horizontal = BeamUi.space4, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showImport) {
            IconButton(
                onClick = onImportPdfClick,
                enabled = importPdfEnabled,
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .semantics { role = Role.Button }
            ) {
                Icon(
                    imageVector = BeamIcons.Import,
                    contentDescription = stringResource(R.string.import_pdf),
                    tint = if (importPdfEnabled) iconColor else disabledIconColor,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
        IconButton(
            onClick = onSearchClick,
            modifier = Modifier
                .size(BeamUi.minTouchTarget)
                .semantics { role = Role.Button }
        ) {
            Icon(
                imageVector = BeamIcons.Search,
                contentDescription = searchContentDescription,
                tint = iconColor,
                modifier = Modifier.size(BeamUi.iconMd)
            )
        }
    }
}
