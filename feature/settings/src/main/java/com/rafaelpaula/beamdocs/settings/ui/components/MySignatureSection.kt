package com.rafaelpaula.beamdocs.settings.ui.components

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceLight
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureItem

@Composable
internal fun MySignatureSection(
    savedSignature: SignatureItem?,
    onAddClick: () -> Unit,
    onReplaceClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val palette = settingsPalette()
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val stackActions = adaptivePolicy.useLargeTextRows || maxWidth < 420.dp
        if (savedSignature == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20, vertical = BeamUi.space12),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Text(
                    text = stringResource(R.string.settings_my_signature_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (adaptivePolicy.isVeryLargeFontScale) 4 else 3,
                    overflow = TextOverflow.Clip
                )
                Button(
                    onClick = onAddClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.buttonHeight),
                    shape = RoundedCornerShape(BeamRadius.md)
                ) {
                    Icon(
                        BeamIcons.Signature,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.signatureActionIconSize)
                    )
                    Spacer(Modifier.width(BeamUi.space8))
                    Text(
                        text = stringResource(R.string.settings_add_signature),
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                }
            }
            return@BoxWithConstraints
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space20, vertical = BeamUi.space12),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.signaturePreviewHeight)
                    .clip(RoundedCornerShape(BeamRadius.md))
                    .clickable { onReplaceClick() },
                color = SurfaceLight,
                border = BorderStroke(
                    BeamUi.borderThin,
                    palette.primary.copy(alpha = 0.35f)
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    // The saved signature always lives at the same path, so Coil would
                    // serve the stale cached bitmap after a replace. Key the caches on
                    // the file's last-modified time so a new signature actually shows.
                    val context = LocalContext.current
                    val signatureModel = remember(savedSignature.filePath, savedSignature.createdAt) {
                        ImageRequest.Builder(context)
                            .data(savedSignature.filePath)
                            .memoryCacheKey("${savedSignature.filePath}:${savedSignature.createdAt}")
                            .diskCacheKey("${savedSignature.filePath}:${savedSignature.createdAt}")
                            .build()
                    }
                    AsyncImage(
                        model = signatureModel,
                        contentDescription = stringResource(R.string.cd_signature_preview),
                        modifier = Modifier.padding(BeamUi.signaturePreviewPadding),
                        contentScale = ContentScale.Fit
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(BeamUi.signatureContentSpacing)
            ) {
                Text(
                    text = stringResource(R.string.settings_signature_saved_local),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Clip
                )
                Text(
                    text = stringResource(R.string.premium_status_saved_locally),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (adaptivePolicy.isVeryLargeFontScale) 3 else 2,
                    overflow = TextOverflow.Clip
                )
            }
            SignatureActions(
                stack = stackActions,
                onReplaceClick = onReplaceClick,
                onDeleteClick = onDeleteClick
            )
        }
    }
}

@Composable
private fun SignatureActions(
    stack: Boolean,
    onReplaceClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val actionContent: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedButton(
            onClick = onReplaceClick,
            modifier = modifier.heightIn(min = BeamUi.buttonHeight),
            shape = RoundedCornerShape(BeamRadius.md)
        ) {
            Text(
                text = stringResource(R.string.settings_replace_signature),
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
        OutlinedButton(
            onClick = onDeleteClick,
            modifier = modifier.heightIn(min = BeamUi.buttonHeight),
            shape = RoundedCornerShape(BeamRadius.md),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Icon(
                BeamIcons.Delete,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.signatureActionIconSize)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(R.string.settings_delete_signature),
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
    }

    if (stack) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            actionContent(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            actionContent(Modifier.weight(1f))
        }
    }
}
