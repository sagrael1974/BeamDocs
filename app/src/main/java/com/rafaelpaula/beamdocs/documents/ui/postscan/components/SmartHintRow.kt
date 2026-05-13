package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

@Composable
internal fun SmartHintRow(
    isPro: Boolean,
    ocrStatus: OcrStatus,
    suggestedName: String?,
    proposedFolderName: String?,
    categoryLabelRes: Int?,
    canUndoAutoPrefill: Boolean,
    autoPrefilledFolder: Boolean,
    canCreateSuggestedFolder: Boolean,
    onUndoAutoPrefill: () -> Unit,
    onApplyManual: () -> Unit,
    onCreateSuggestedFolder: () -> Unit
) {
    val ocrReady = ocrStatus == OcrStatus.DONE

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            canUndoAutoPrefill && suggestedName != null -> SmartHintSurface(
                primaryText = stringResource(R.string.smart_auto_prefill_title),
                secondaryText = stringResource(
                    if (autoPrefilledFolder) {
                        R.string.smart_auto_prefill_body
                    } else {
                        R.string.smart_auto_prefill_name_body
                    }
                ),
                actionLabel = stringResource(R.string.undo),
                onAction = onUndoAutoPrefill
            )
            isPro && ocrReady && suggestedName != null -> {
                val label = proposedFolderName
                    ?: categoryLabelRes?.let { stringResource(it) }
                    ?: suggestedName
                SmartHintSurface(
                    primaryText = stringResource(R.string.smart_suggestion_inline, label),
                    secondaryText = null,
                    actionLabel = stringResource(R.string.smart_apply),
                    onAction = onApplyManual
                )
            }
            !isPro && ocrReady && categoryLabelRes != null -> {
                SmartHintSurface(
                    primaryText = stringResource(R.string.smart_free_hint, stringResource(categoryLabelRes)),
                    secondaryText = null,
                    actionLabel = null,
                    onAction = null
                )
            }
            else -> Unit
        }

        if (isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null) {
            SmartHintSurface(
                primaryText = stringResource(R.string.smart_suggestion_inline, proposedFolderName),
                secondaryText = null,
                actionLabel = stringResource(R.string.smart_create_folder),
                onAction = onCreateSuggestedFolder
            )
        }
    }
}

@Composable
internal fun SmartHintSurface(
    primaryText: String,
    secondaryText: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!secondaryText.isNullOrBlank()) {
                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
internal fun categoryFolderName(category: String): String = stringResource(
    when (category) {
        "invoice" -> R.string.category_folder_invoice
        "receipt" -> R.string.category_folder_receipt
        "contract" -> R.string.category_folder_contract
        "tax" -> R.string.category_folder_tax
        "note" -> R.string.category_folder_note
        else -> R.string.category_folder_other
    }
)
