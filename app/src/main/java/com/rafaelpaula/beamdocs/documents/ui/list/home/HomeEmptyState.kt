package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeEmptyState(
    onScanClick: () -> Unit,
    onImportClick: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = BeamUi.space8),
        contentAlignment = Alignment.Center
    ) {
        val compactHeight = maxHeight < 560.dp
        val artworkSize = when {
            maxHeight < 520.dp -> 92.dp
            maxHeight < 680.dp -> 116.dp
            else -> 132.dp
        }
        val heroGap = if (compactHeight) BeamUi.space20 else BeamUi.space32
        val actionGap = if (compactHeight) BeamUi.space24 else BeamUi.space32

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.onboarding_scanner),
                contentDescription = null,
                modifier = Modifier.size(artworkSize)
            )
            Spacer(Modifier.height(heroGap))
            Text(
                text = buildAnnotatedString {
                    append(stringResource(R.string.empty_desk_title_line_one))
                    append("\n")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                        append(stringResource(R.string.empty_desk_title_accent))
                    }
                    append("\n")
                    append(stringResource(R.string.empty_desk_title_line_two))
                },
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space12)
            )
            Spacer(Modifier.height(actionGap))
            ScanDocumentButton(onClick = onScanClick)
            Spacer(Modifier.height(BeamUi.space12))
            TextButton(
                onClick = onImportClick,
                modifier = Modifier.height(BeamUi.minTouchTarget)
            ) {
                Text(
                    text = stringResource(R.string.empty_import_action),
                    style = BeamType.buttonLabel,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ScanDocumentButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .height(BeamUi.thumbnailCompact)
            .clip(RoundedCornerShape(BeamRadius.xl))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = BeamUi.space20),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.CameraAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(BeamUi.iconLg)
        )
        Spacer(Modifier.width(BeamUi.space16))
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
}
