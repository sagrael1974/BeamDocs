package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDocsWordmark
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeTopBar(
    onSearchClick: () -> Unit,
    selectionCount: Int = 0,
    onClearSelection: () -> Unit = {},
    showImportAction: Boolean = false,
    importPdfEnabled: Boolean = true,
    onImportPdfClick: () -> Unit = {}
) {
    val selectionActive = selectionCount > 0
    BeamTopLevelHeader(
        titleContent = {
            if (selectionActive) {
                Text(
                    text = stringResource(R.string.selection_count, selectionCount),
                    style = BeamScreenTitleStyle.copy(fontWeight = FontWeight.Bold),
                    color = BeamColors.current.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                HomeHeaderWordmark()
            }
        },
        modifier = Modifier.semantics {
            if (selectionActive) liveRegion = LiveRegionMode.Polite
        },
        action = {
            Row {
                if (selectionActive) {
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.size(BeamUi.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = BeamIcons.Close,
                            contentDescription = stringResource(R.string.cd_clear_selection)
                        )
                    }
                } else {
                    HomeTopActionPill(
                        showImport = showImportAction,
                        importPdfEnabled = importPdfEnabled,
                        onImportPdfClick = onImportPdfClick,
                        onSearchClick = onSearchClick
                    )
                }
            }
        }
    )
}

@Composable
private fun HomeTopActionPill(
    showImport: Boolean,
    importPdfEnabled: Boolean,
    onImportPdfClick: () -> Unit,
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
                contentDescription = stringResource(R.string.search_documents_pro),
                tint = iconColor,
                modifier = Modifier.size(BeamUi.iconMd)
            )
        }
    }
}

@Composable
private fun HomeHeaderWordmark() {
    BeamDocsWordmark(
        style = BeamBrandTitleStyle.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 24.sp,
            lineHeight = 30.sp
        ),
        color = BeamColors.current.textSub
    )
}
