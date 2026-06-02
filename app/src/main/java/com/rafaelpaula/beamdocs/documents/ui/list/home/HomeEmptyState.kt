package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun HomeEmptyState(
    onScanClick: () -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                top = BeamUi.space8,
                start = BeamUi.space8,
                end = BeamUi.space8
            )
    ) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            height = maxHeight,
            fontScale = LocalDensity.current.fontScale
        )
        val compactHeight = maxHeight < 560.dp || adaptivePolicy.isVeryLargeFontScale
        val illustrationWidth = when {
            adaptivePolicy.isExtremeFontScale -> 132.dp
            maxHeight < 520.dp -> 132.dp
            maxHeight < 680.dp -> 156.dp
            else -> 184.dp
        }
        val heroGap = if (compactHeight) BeamUi.space12 else BeamUi.space24
        val actionGap = if (compactHeight) BeamUi.space16 else BeamUi.space20
        val titleMaxLines = when {
            adaptivePolicy.isExtremeFontScale -> 4
            adaptivePolicy.isVeryLargeFontScale -> 3
            else -> 2
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HomeHeroIllustration(
                modifier = Modifier.width(illustrationWidth)
            )
            Spacer(Modifier.height(heroGap))
            Text(
                text = buildAnnotatedString {
                    append(stringResource(R.string.empty_desk_title_line_one))
                    append("\n")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                        append(stringResource(R.string.empty_desk_title_accent))
                    }
                },
                color = MaterialTheme.colorScheme.onSurface,
                style = if (adaptivePolicy.isExtremeFontScale) {
                    MaterialTheme.typography.headlineSmall
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space12)
            )
            Spacer(Modifier.height(BeamUi.space8))
            Text(
                text = stringResource(R.string.empty_desk_title_line_two),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = BeamType.cardMeta,
                textAlign = TextAlign.Center,
                maxLines = adaptivePolicy.supportingMaxLines,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(horizontal = BeamUi.space24)
            )
            Spacer(Modifier.height(actionGap))
            ScanDocumentButton(onClick = onScanClick)
            Spacer(Modifier.height(BeamUi.space24))
            Text(
                text = stringResource(R.string.scan_first_document),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = BeamType.caption,
                textAlign = TextAlign.Center,
                maxLines = adaptivePolicy.supportingMaxLines.coerceAtMost(2),
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space12)
            )
            Spacer(Modifier.height(BeamUi.space24))
            ImportPdfButton(onClick = onImportClick)
        }
    }
}

@Composable
private fun ImportPdfButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.buttonHeight)
            .clip(RoundedCornerShape(BeamRadius.lg))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f), RoundedCornerShape(BeamRadius.lg))
            .clickable(onClick = onClick)
            .padding(horizontal = BeamUi.space20, vertical = BeamUi.space8),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.UploadFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.empty_import_action),
            style = BeamType.buttonLabel,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun HomeHeroIllustration(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(1.08f)
            .defaultMinSize(minHeight = 136.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .aspectRatio(0.76f)
                .clip(RoundedCornerShape(BeamRadius.xl))
                .background(BeamSurface.surfaceRaised)
                .border(1.dp, BeamSurface.borderSubtle, RoundedCornerShape(BeamRadius.xl))
                .padding(BeamUi.space16)
        ) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(BeamUi.space48)
            )
            DocumentPreviewLine(widthFraction = 0.86f, modifier = Modifier.padding(top = BeamUi.space16))
            DocumentPreviewLine(widthFraction = 0.64f, modifier = Modifier.padding(top = BeamUi.space32))
            DocumentPreviewLine(widthFraction = 0.76f, modifier = Modifier.padding(top = BeamUi.space48))
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(BeamRadius.pill))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-BeamUi.space20), y = BeamUi.space16)
                .size(BeamUi.minTouchTarget)
                .clip(RoundedCornerShape(BeamRadius.pill))
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(BeamUi.iconLg)
            )
        }
    }
}

@Composable
private fun DocumentPreviewLine(
    widthFraction: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(BeamUi.space8)
            .clip(RoundedCornerShape(BeamRadius.pill))
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f))
    )
}

@Composable
private fun ScanDocumentButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.thumbnailMedium)
            .clip(RoundedCornerShape(BeamRadius.xl))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = BeamUi.space24, vertical = BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(BeamUi.space40)
                .clip(RoundedCornerShape(BeamRadius.md))
                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(BeamUi.iconLg)
            )
        }
        Spacer(Modifier.width(BeamUi.space16))
        Text(
            text = stringResource(R.string.scan_paper_document),
            color = MaterialTheme.colorScheme.onPrimary,
            style = BeamType.cardTitle,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Clip,
            modifier = Modifier.weight(1f)
        )
    }
}
