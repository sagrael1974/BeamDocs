package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun SmartFolderChoiceGroup(
    selectedFolderName: String?, options: List<Pair<String?, String>>, onSelect: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Text(stringResource(R.string.smart_folder), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        options.forEach { (key, label) -> SmartFolderChoiceRow(label, selectedFolderName == key) { onSelect(key) } }
    }
}

@Composable
private fun SmartFolderChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = BeamColors.current
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = BeamUi.minTouchTarget), shape = RoundedCornerShape(BeamRadius.md), color = if (selected) palette.secondaryCont else palette.surface, contentColor = if (selected) palette.onSecondaryCont else palette.text, border = BorderStroke(1.dp, if (selected) palette.secondary else palette.borderSoft)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = BeamUi.space12, vertical = BeamUi.space10), verticalAlignment = Alignment.CenterVertically) {
            Icon(BeamIcons.Folder, null, tint = if (selected) palette.secondary else palette.iconSecondary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(BeamUi.space10))
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(BeamUi.space8))
            Surface(shape = RoundedCornerShape(BeamRadius.pill), color = if (selected) palette.secondary else Color.Transparent, border = BorderStroke(1.dp, if (selected) palette.secondary else palette.outline), modifier = Modifier.size(24.dp)) {
                if (selected) Icon(BeamIcons.Check, null, tint = palette.onSecondary, modifier = Modifier.padding(4.dp))
            }
        }
    }
}
