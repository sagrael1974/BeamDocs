package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.R

@Composable
internal fun SaveActions(
    requiresSignature: Boolean,
    isNameValid: Boolean,
    onSave: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (requiresSignature) {
            Button(
                onClick = { onSave(true) },
                enabled = isNameValid,
                modifier = Modifier.fillMaxWidth().heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(12.dp),
                contentPadding = ButtonDefaults.ContentPadding
            ) {
                Icon(Icons.Default.Draw, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.sign_now), fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { onSave(false) },
                enabled = isNameValid,
                modifier = Modifier.fillMaxWidth().heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.save_sign_later), fontWeight = FontWeight.SemiBold)
            }
        } else {
            Button(
                onClick = { onSave(false) },
                enabled = isNameValid,
                modifier = Modifier.fillMaxWidth().heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.post_scan_save), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
