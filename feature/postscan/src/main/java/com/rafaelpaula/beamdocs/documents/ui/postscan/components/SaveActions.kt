package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun SaveActions(
    isNameValid: Boolean,
    onSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Button(
            onClick = onSave,
            enabled = isNameValid,
            modifier = Modifier.fillMaxWidth().heightIn(min = BeamUi.inputHeight),
            shape = RoundedCornerShape(BeamRadius.pill)
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(Modifier.width(BeamUi.space8))
            Text(stringResource(R.string.post_scan_save), fontWeight = FontWeight.SemiBold)
        }
    }
}
