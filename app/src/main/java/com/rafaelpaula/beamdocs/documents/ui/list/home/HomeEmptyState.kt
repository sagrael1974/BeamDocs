package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamEmptyState
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType

@Composable
internal fun HomeEmptyState(
    onScanClick: () -> Unit,
    onImportClick: () -> Unit
) {
    BeamEmptyState(
        image = painterResource(R.drawable.onboarding_scanner),
        title = stringResource(R.string.empty_desk_message),
        primaryAction = {
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onScanClick)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        text = stringResource(R.string.scan_paper_document),
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = BeamType.buttonLabel,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.scan_first_document),
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f),
                        style = BeamType.caption
                    )
                }
            }
        },
        secondaryActionLabel = stringResource(R.string.empty_import_action),
        onSecondaryAction = onImportClick
    )
}
