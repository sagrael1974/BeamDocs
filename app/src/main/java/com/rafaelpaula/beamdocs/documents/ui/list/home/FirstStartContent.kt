package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rafaelpaula.beamdocs.R

@Composable
internal fun FirstStartContent(
    isPro: Boolean,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onScanClick: () -> Unit,
    onImportClick: () -> Unit
) {
    val background = Color(0xFF050B10)
    val surface = Color(0xFF0C141B)
    val border = Color(0xFF1F2A34)
    val primary = Color(0xFF2ED8C3)
    val textPrimary = Color(0xFFF4F7FA)
    val textSecondary = Color(0xFF9AA3AD)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HomeStartTopBar(
            isPro = isPro,
            primary = primary,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            onSearchClick = onSearchClick,
            onSettingsClick = onSettingsClick
        )
        Spacer(Modifier.height(34.dp))
        FirstStartHeroIllustration()
        Spacer(Modifier.height(26.dp))
        Text(
            text = stringResource(R.string.empty_hero_title_line1),
            color = textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 28.sp,
            textAlign = TextAlign.Center
        )
        val line2Prefix = stringResource(R.string.empty_hero_title_line2_prefix).trim()
        val line2Highlight = stringResource(R.string.empty_hero_title_highlight)
        val line2 = buildAnnotatedString {
            withStyle(SpanStyle(color = textPrimary)) {
                append(line2Prefix)
            }
            append(" ")
            withStyle(SpanStyle(color = primary)) {
                append(line2Highlight)
            }
        }
        Text(
            text = line2,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 28.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_desk_message),
            color = textSecondary,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        FirstStartFeatureRow(primary = primary, textPrimary = textPrimary, textSecondary = textSecondary)
        Spacer(Modifier.height(32.dp))
        FirstStartPrimaryButton(
            primary = primary,
            title = stringResource(R.string.scan_paper_document),
            subtitle = stringResource(R.string.scan_first_document),
            onClick = onScanClick
        )
        Spacer(Modifier.height(12.dp))
        FirstStartSecondaryButton(
            surface = surface,
            border = border,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            title = stringResource(R.string.empty_import_action),
            onClick = onImportClick
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun HomeStartTopBar(
    isPro: Boolean,
    primary: Color,
    textPrimary: Color,
    textSecondary: Color,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.app_name),
            color = primary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        if (isPro) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = "PRO",
                modifier = Modifier
                    .border(1.dp, primary.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                    .background(primary.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                color = primary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearchClick) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = stringResource(R.string.search_documents_pro),
                tint = textSecondary
            )
        }
        IconButton(onClick = onSettingsClick) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.settings),
                tint = textSecondary
            )
        }
    }
}

@Composable
private fun FirstStartHeroIllustration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.onboarding_scanner),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .height(190.dp),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun FirstStartFeatureRow(
    primary: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        FirstStartFeatureItem(
            icon = Icons.Default.Security,
            title = stringResource(R.string.empty_feature_private_title),
            body = stringResource(R.string.empty_feature_private_body),
            primary = primary,
            textPrimary = textPrimary,
            textSecondary = textSecondary
        )
        FirstStartFeatureItem(
            icon = Icons.Default.Search,
            title = stringResource(R.string.empty_feature_search_title),
            body = stringResource(R.string.empty_feature_search_body),
            primary = primary,
            textPrimary = textPrimary,
            textSecondary = textSecondary
        )
        FirstStartFeatureItem(
            icon = Icons.Default.Bolt,
            title = stringResource(R.string.empty_feature_fast_title),
            body = stringResource(R.string.empty_feature_fast_body),
            primary = primary,
            textPrimary = textPrimary,
            textSecondary = textSecondary
        )
    }
}

@Composable
private fun FirstStartFeatureItem(
    icon: ImageVector,
    title: String,
    body: String,
    primary: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Column(
        modifier = Modifier.width(96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = primary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = textPrimary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            color = textSecondary,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FirstStartPrimaryButton(
    primary: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, color = Color.Black, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color.Black.copy(alpha = 0.66f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun FirstStartSecondaryButton(
    surface: Color,
    border: Color,
    textPrimary: Color,
    textSecondary: Color,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(surface.copy(alpha = 0.4f))
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Description, contentDescription = null, tint = textSecondary, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            color = textPrimary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}
