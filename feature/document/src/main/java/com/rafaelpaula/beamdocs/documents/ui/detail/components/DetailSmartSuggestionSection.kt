package com.rafaelpaula.beamdocs.documents.ui.detail.components

import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Modal bottom sheet for reviewing and editing the Smart suggestion.
 *
 * UI-only: the sheet exposes only the visible Smart draft (name and folder; an
 * import's draft is its folder alone).
 * The document category remains an internal signal passed through on apply.
 * Local edits live only while the sheet is on screen – closing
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
    onIgnore: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(document.id, document.suggestedName) {
        mutableStateOf(document.suggestedName?.takeIf { document.allowsNameSuggestion } ?: document.displayName)
    }
    var folderName by remember(document.id, proposedFolderName) { mutableStateOf(proposedFolderName) }

    val folderOptions = (
        listOfNotNull(proposedFolderName?.let { it to it }) +
            listOf(null to stringResource(R.string.no_folder)) +
            folders.map { it.name to it.name }
        )
        .distinctBy { it.first?.lowercase(Locale.ROOT) ?: "" }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val palette = BeamColors.current
    // Hide the sheet with its exit animation, then run the parent callback that
    // removes it from composition (and discards the local edits).
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }
        action()
    }

    BeamBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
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
            SmartEditHeader()

            // An import reviews its folder only; the name stays the file's own.
            if (document.allowsNameSuggestion) {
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
            }

            SmartFolderChoiceGroup(
                selectedFolderName = folderName,
                options = folderOptions,
                onSelect = { folderName = it }
            )

            SmartEditActions(
                applyEnabled = name.isNotBlank(),
                onApply = { closeThen { onApply(name, document.category, folderName) } },
                onCancel = { closeThen(onDismiss) },
                onIgnore = { closeThen(onIgnore) }
            )
        }
    }
}

/** Sheet header: the smart mark, the title and the one line of context. */
@Composable
private fun SmartEditHeader() {
    val palette = BeamColors.current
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
}

/**
 * Apply, cancel and ignore. Cancel and ignore look alike but are not: cancel
 * leaves the suggestion pending, ignore persists a fingerprint that keeps it
 * from coming back.
 */
@Composable
private fun SmartEditActions(
    applyEnabled: Boolean,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    onIgnore: () -> Unit
) {
    val palette = BeamColors.current
    Button(
        onClick = onApply,
        enabled = applyEnabled,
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

    HorizontalDivider(color = palette.divider)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        TextButton(
            onClick = onCancel,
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
            Text(stringResource(R.string.cancel), maxLines = 2)
        }
        TextButton(
            onClick = onIgnore,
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
            Text(stringResource(R.string.smart_ignore), maxLines = 2)
        }
    }
}
// The sheet remains the only confirmation surface for Smart suggestions.
