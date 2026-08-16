package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickAction
import com.rafaelpaula.beamdocs.core.ui.components.BeamQuickActions
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

@Composable
internal fun PostScanToolRail(
    onShare: () -> Unit,
    onAdd: () -> Unit,
    onSign: () -> Unit,
    canSign: Boolean
) {
    val palette = postScanPalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        BeamQuickActions(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space8),
            preferredColumns = 3,
            actions = listOf(
                BeamQuickAction(
                    label = stringResource(R.string.post_scan_action_share),
                    icon = BeamIcons.Share,
                    onClick = onShare
                ),
                BeamQuickAction(
                    label = stringResource(R.string.post_scan_action_add_reminder),
                    icon = BeamIcons.Reminder,
                    onClick = onAdd
                ),
                BeamQuickAction(
                    label = stringResource(R.string.post_scan_action_save_and_sign),
                    icon = BeamIcons.Signature,
                    onClick = onSign,
                    enabled = canSign
                )
            )
        )
    }
}

@Composable
internal fun PostScanDueDateRow(
    dueDateValue: String?,
    dueDateIsSuggested: Boolean,
    onClick: () -> Unit
) {
    val palette = postScanPalette()
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Icon(
                imageVector = BeamIcons.Reminder,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Text(
                text = stringResource(R.string.reminder_due_date_label),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dueDateValue ?: stringResource(R.string.post_scan_due_date_add),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = if (dueDateValue == null) palette.textMuted else palette.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (dueDateIsSuggested) {
                Text(
                    text = stringResource(R.string.reminder_ocr_suggestion_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(R.string.change_signature_photo),
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
