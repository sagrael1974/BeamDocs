package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.home.hero.SmartSnapHero

@Composable
internal fun HomeEmptyState(
    modifier: Modifier = Modifier,
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = BeamUi.space8)
    ) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            height = maxHeight,
            fontScale = LocalDensity.current.fontScale
        )
        val compactHeight = maxHeight < 560.dp || adaptivePolicy.isVeryLargeFontScale
        val sceneWidth = when {
            adaptivePolicy.isExtremeFontScale -> 260.dp
            compactHeight -> 286.dp
            else -> 344.dp
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SmartSnapHero(
                modifier = Modifier
                    .widthIn(max = sceneWidth)
                    .fillMaxWidth()
            )
            Spacer(Modifier.height(if (compactHeight) BeamUi.space20 else BeamUi.space24))
            HighlightedWelcomeTitle(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space12),
                style = welcomeTitleStyle(adaptivePolicy)
            )
            Spacer(Modifier.height(BeamUi.space8))
            Text(
                text = stringResource(R.string.empty_welcome_body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                maxLines = if (adaptivePolicy.isExtremeFontScale) 4 else 2,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
            )
            Spacer(Modifier.height(BeamUi.space24))
            HomeEmptyStateActions(
                onScanClick = onScanClick,
                onImportPdfClick = onImportPdfClick
            )
            Spacer(Modifier.height(BeamUi.space24))
        }
    }
}

@Composable
private fun HomeEmptyStateActions(
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit
) {
    Button(
        onClick = onScanClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20)
            .height(BeamUi.minTouchTarget)
    ) {
        Text(stringResource(R.string.scan_paper_document))
    }
    Spacer(Modifier.height(BeamUi.space8))
    OutlinedButton(
        onClick = onImportPdfClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20)
            .height(BeamUi.minTouchTarget)
    ) {
        Text(stringResource(R.string.import_pdf))
    }
}

@Composable
private fun welcomeTitleStyle(adaptivePolicy: BeamUi.AdaptivePolicy): TextStyle =
    if (adaptivePolicy.isExtremeFontScale) {
        MaterialTheme.typography.titleLarge.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 30.sp
        )
    } else {
        MaterialTheme.typography.headlineSmall.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 25.sp,
            lineHeight = 31.sp
        )
    }

@Composable
private fun HighlightedWelcomeTitle(
    style: TextStyle,
    modifier: Modifier = Modifier
) {
    val prefix = stringResource(R.string.empty_welcome_title_prefix)
    val accent = stringResource(R.string.empty_welcome_title_accent)
    Text(
        text = buildAnnotatedString {
            append(prefix)
            append(" ")
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                append(accent)
            }
        },
        color = MaterialTheme.colorScheme.onSurface,
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 3,
        overflow = TextOverflow.Clip,
        modifier = modifier
    )
}
