package com.rafaelpaula.beamdocs.settings.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.settings.ui.AutoRestoreUiState
import com.rafaelpaula.beamdocs.settings.ui.content.formatBackupTimestamp
import com.rafaelpaula.beamdocs.settings.ui.settingsPalette

/**
 * Shows what each candidate backup would restore before anything is written.
 *
 * Restoring copies documents in, it never replaces the library, so the sheet states the counts it
 * found and lets the user pick which source to read from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AutoRestorePreviewSheet(
    state: AutoRestoreUiState,
    onSelected: (AutoRestoreSelectedRef) -> Unit,
    onRunRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    BeamBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = BeamUi.sheetMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = BeamUi.sheetHorizontalPadding,
                    vertical = BeamUi.sheetVerticalPadding
                ),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.restore_auto_preview_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = stringResource(R.string.restore_auto_preview_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = stringResource(R.string.restore_auto_copy_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.previews.forEach { preview ->
                    AutoRestorePreviewCard(
                        preview = preview,
                        selected = preview.selectedRef == state.selectedRef,
                        onSelected = onSelected
                    )
                }
                state.lastResult?.let { result ->
                    Text(
                        text = stringResource(
                            R.string.restore_auto_result_summary,
                            result.restored,
                            result.skipped,
                            result.failed
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // The counters cannot say that a restored PDF lost its folder or its OCR
                    // request, so that stays visible for as long as the result is.
                    if (result.followUpFailed > 0) {
                        Text(
                            text = stringResource(R.string.restore_auto_follow_up_issues),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                AutoRestoreActionButton(
                    state = state,
                    onRunRestore = onRunRestore,
                    onDismiss = onDismiss
                )
            }
            Spacer(Modifier.height(BeamUi.space12))
        }
    }
}

@Composable
private fun AutoRestorePreviewCard(
    preview: AutoRestorePreview,
    selected: Boolean,
    onSelected: (AutoRestoreSelectedRef) -> Unit
) {
    val palette = settingsPalette()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.md),
        color = if (selected) palette.primaryCont else palette.surfaceMuted,
        border = BorderStroke(
            width = if (selected) BeamUi.borderThin else BeamUi.borderHairline,
            color = if (selected) palette.primary.copy(alpha = 0.32f) else palette.borderSoft
        ),
        onClick = { onSelected(preview.selectedRef) }
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space12),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = selected, onClick = { onSelected(preview.selectedRef) })
                Spacer(Modifier.width(BeamUi.space8))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.restore_auto_source,
                            preview.selectedRef.sourceLabel
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = preview.selectedRef.manifestIdentity,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = stringResource(
                    R.string.restore_auto_preview_counts,
                    preview.restorableCount,
                    preview.skippedCount
                ),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = stringResource(
                    R.string.restore_auto_updated_at,
                    formatBackupTimestamp(preview.selectedRef.backupUpdatedAt)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (preview.folderNames.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.restore_auto_folders,
                        preview.folderNames.joinToString()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * One button for the whole flow: it runs the restore, and once the run has reported a result it
 * becomes the way out, so a finished restore is never confused with an offer to run it again.
 */
@Composable
private fun AutoRestoreActionButton(
    state: AutoRestoreUiState,
    onRunRestore: () -> Unit,
    onDismiss: () -> Unit
) {
    val restoreFinished = state.lastResult != null && !state.isRunning
    Button(
        onClick = { if (restoreFinished) onDismiss() else onRunRestore() },
        enabled = restoreFinished || (state.selectedRef != null && !state.isRunning),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.buttonHeight)
    ) {
        Text(
            text = when {
                state.isRunning -> stringResource(R.string.restore_auto_running)
                restoreFinished -> stringResource(R.string.close)
                else -> stringResource(R.string.restore_auto_run)
            },
            maxLines = 2,
            overflow = TextOverflow.Clip,
            textAlign = TextAlign.Center
        )
    }
}
