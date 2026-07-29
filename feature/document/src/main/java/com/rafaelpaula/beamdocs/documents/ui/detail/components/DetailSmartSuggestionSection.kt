package com.rafaelpaula.beamdocs.documents.ui.detail.components

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.detail.SmartPresentation
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Above which font scale the CTA moves below the text instead of sharing the
 * baseline row, so a long label can never push the action off screen.
 */
private const val SmartRowStackedFontScale = 1.5f

/**
 * Low, single-action Smart suggestion row.
 *
 * Tapping the row itself always opens review – it never applies anything.
 * Only the visible CTA may perform a direct action, and only for the
 * high-confidence single-field variants.
 */
@Composable
internal fun DetailSmartSuggestionRow(
    presentation: SmartPresentation,
    onReview: () -> Unit,
    onApplyName: (String) -> Unit,
    onApplyFolder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val content = smartRowContent(
        presentation = presentation,
        onReview = onReview,
        onApplyName = onApplyName,
        onApplyFolder = onApplyFolder
    ) ?: return
    val palette = BeamColors.current
    val stacked = LocalDensity.current.fontScale >= SmartRowStackedFontScale

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.compactAction),
        color = palette.secondaryCont,
        border = BorderStroke(
            1.dp,
            palette.secondary.copy(alpha = if (palette.isDark) 0.14f else 0.22f)
        )
    ) {
        Column(
            modifier = Modifier
                .clickable(
                    onClickLabel = stringResource(R.string.smart_row_open_review),
                    onClick = onReview
                )
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (stacked) 0.dp else BeamUi.space40),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.Sparkle,
                    contentDescription = null,
                    tint = palette.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(BeamUi.space10))
                SmartRowText(
                    label = content.label,
                    value = content.value,
                    modifier = Modifier.weight(1f)
                )
                if (!stacked) {
                    Spacer(Modifier.width(BeamUi.space8))
                    SmartRowAction(label = content.ctaLabel, onClick = content.ctaAction)
                }
            }
            if (stacked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    SmartRowAction(label = content.ctaLabel, onClick = content.ctaAction)
                }
            }
        }
    }
}

@Composable
private fun SmartRowText(
    label: String?,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmartRowAction(label: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        shape = RoundedCornerShape(BeamRadius.compactAction),
        contentPadding = PaddingValues(horizontal = BeamUi.space12, vertical = BeamUi.space6)
    ) {
        Text(
            text = label,
            maxLines = 1,
            softWrap = false,
            style = MaterialTheme.typography.labelLarge,
            color = BeamColors.current.secondary
        )
    }
}

private class SmartRowContent(
    val label: String?,
    val value: String,
    val ctaLabel: String,
    val ctaAction: () -> Unit
)

@Composable
private fun smartRowContent(
    presentation: SmartPresentation,
    onReview: () -> Unit,
    onApplyName: (String) -> Unit,
    onApplyFolder: (String) -> Unit
): SmartRowContent? = when (presentation) {
    is SmartPresentation.ApplyName -> SmartRowContent(
        label = stringResource(R.string.smart_row_suggested_name),
        value = presentation.name,
        ctaLabel = stringResource(R.string.smart_row_action_rename),
        ctaAction = { onApplyName(presentation.name) }
    )

    is SmartPresentation.ApplyFolder -> SmartRowContent(
        label = stringResource(R.string.smart_row_suggested_folder),
        value = presentation.folderName,
        ctaLabel = stringResource(R.string.smart_row_action_move),
        ctaAction = { onApplyFolder(presentation.folderName) }
    )

    SmartPresentation.ReviewCombined -> SmartRowContent(
        label = null,
        value = stringResource(R.string.smart_row_suggestions_found),
        ctaLabel = stringResource(R.string.smart_row_action_review),
        ctaAction = onReview
    )

    SmartPresentation.ReviewMedium -> SmartRowContent(
        label = null,
        value = stringResource(R.string.smart_row_suggestion_to_review),
        ctaLabel = stringResource(R.string.smart_row_action_review),
        ctaAction = onReview
    )

    SmartPresentation.None -> null
}

/**
 * Modal bottom sheet for reviewing and editing the Smart suggestion.
 *
 * UI-only: the same contract as the previous dialog (name, category, folder)
 * is preserved. Local edits live only while the sheet is on screen – closing
 * via Apply, Cancel, Ignore, Back, scrim or drag discards them, so a cancelled
 * edit never survives to the next open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SmartSuggestionEditSheet(
    document: DocumentDetailUiModel,
    folders: List<FolderItem>,
    proposedFolderName: String?,
    onApply: (String, String?, String?) -> Unit,
    onChangeDocumentType: () -> Unit,
    onIgnore: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(document.id, document.suggestedName) {
        mutableStateOf(document.suggestedName ?: document.displayName)
    }
    var folderName by remember(document.id, proposedFolderName) { mutableStateOf(proposedFolderName) }

    val folderOptions = (
        listOfNotNull(proposedFolderName?.let { it to it }) +
            listOf(null to stringResource(R.string.no_folder)) +
            folders.map { it.name to it.name }
        )
        .distinctBy { it.first?.lowercase(Locale.ROOT) ?: "" }
    val typeLabel = document.categoryLabel?.let { stringResource(it) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val palette = BeamColors.current
    // Hide the sheet with its exit animation, then run the parent callback that
    // removes it from composition (and discards the local edits).
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }
        action()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = palette.surfaceHigh,
        contentColor = palette.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = BeamUi.sheetHorizontalPadding)
                .padding(bottom = BeamUi.bottomSheetBottomPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
                Icon(
                    imageVector = BeamIcons.Sparkle,
                    contentDescription = null,
                    tint = palette.secondary,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(R.string.smart_edit_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.smart_edit_context),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSub
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.rename_hint)) },
                singleLine = true,
                isError = name.isBlank(),
                trailingIcon = {
                    Icon(
                        imageVector = BeamIcons.Edit,
                        contentDescription = null,
                        tint = palette.iconSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            SmartFolderChoiceGroup(
                selectedFolderName = folderName,
                options = folderOptions,
                onSelect = { folderName = it }
            )

            if (typeLabel != null) {
                SmartDocumentTypeContextRow(
                    typeLabel = typeLabel,
                    onChangeDocumentType = { closeThen(onChangeDocumentType) }
                )
            }

            Button(
                onClick = { closeThen { onApply(name, document.category, folderName) } },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(BeamRadius.md),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BeamUi.minTouchTarget)
            ) {
                Icon(
                    imageVector = BeamIcons.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(stringResource(R.string.smart_apply))
            }

            HorizontalDivider(color = palette.borderSoft)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                TextButton(
                    onClick = { closeThen(onDismiss) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = BeamUi.minTouchTarget)
                ) {
                    Icon(
                        imageVector = BeamIcons.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(BeamUi.space8))
                    Text(stringResource(R.string.smart_edit), maxLines = 1)
                }
                TextButton(
                    onClick = { closeThen(onIgnore) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = BeamUi.minTouchTarget)
                ) {
                    Icon(
                        imageVector = BeamIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(BeamUi.space8))
                    Text(stringResource(R.string.smart_ignore), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SmartFolderChoiceGroup(
    selectedFolderName: String?,
    options: List<Pair<String?, String>>,
    onSelect: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Text(
            text = stringResource(R.string.smart_folder),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
        options.forEach { (key, label) ->
            SmartFolderChoiceRow(
                label = label,
                selected = selectedFolderName == key,
                onClick = { onSelect(key) }
            )
        }
    }
}

@Composable
private fun SmartFolderChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamRadius.md),
        color = if (selected) palette.primaryCont else palette.surface,
        contentColor = if (selected) palette.onPrimaryCont else palette.text,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.primary else palette.borderSoft
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space10),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Folder,
                contentDescription = null,
                tint = if (selected) palette.primary else palette.iconSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(BeamUi.space10))
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(BeamUi.space8))
            Surface(
                shape = RoundedCornerShape(BeamRadius.pill),
                color = if (selected) palette.primary else androidx.compose.ui.graphics.Color.Transparent,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) palette.primary else palette.outline
                ),
                modifier = Modifier.size(24.dp)
            ) {
                if (selected) {
                    Icon(
                        imageVector = BeamIcons.Check,
                        contentDescription = null,
                        tint = palette.onPrimary,
                        modifier = Modifier.padding(4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartDocumentTypeContextRow(
    typeLabel: String,
    onChangeDocumentType: () -> Unit
) {
    val palette = BeamColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = BeamIcons.Document,
            contentDescription = null,
            tint = palette.iconSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = stringResource(R.string.smart_detected_type_value, typeLabel),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSub,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        TextButton(onClick = onChangeDocumentType) {
            Text(
                text = stringResource(R.string.smart_change_type),
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                maxLines = 1
            )
        }
    }
}
