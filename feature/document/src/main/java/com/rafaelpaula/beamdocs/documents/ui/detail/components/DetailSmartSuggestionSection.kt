package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.detail.DetailSmartSuggestionDecision
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel
import java.util.Locale

@Composable
internal fun DetailSmartSuggestionCard(
    document: DocumentDetailUiModel,
    proposedFolderName: String?,
    decision: DetailSmartSuggestionDecision,
    onApply: () -> Unit,
    onEdit: (() -> Unit)?,
    onIgnore: () -> Unit
) {
    val title = stringResource(R.string.smart_suggestion_title)
    val suggestedNameLine = document.suggestedName
        ?.takeIf { decision.hasActionableName }
        ?.let { stringResource(R.string.smart_suggested_name) to it }
    val folderLine = proposedFolderName
        ?.takeIf { decision.hasActionableFolder }
        ?.let { folderName ->
            val value = if (document.preferredFolderName != null) {
                stringResource(R.string.smart_preferred_folder_value, folderName)
            } else {
                folderName
            }
            stringResource(R.string.smart_proposed_folder) to value
        }
    val detailLines = listOfNotNull(suggestedNameLine, folderLine)
    val cardContentDescription = (listOf(title) + detailLines.map { (label, value) -> "$label: $value" })
        .joinToString(". ")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = cardContentDescription
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            detailLines.forEach { (label, value) ->
                SmartSuggestionLine(label = label, value = value)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val compactActionShape = RoundedCornerShape(BeamRadius.compactAction)
                Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1f),
                    shape = compactActionShape,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.smart_apply), maxLines = 1)
                }
                if (onEdit != null) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f),
                        shape = compactActionShape,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Text(stringResource(R.string.smart_edit), maxLines = 1)
                    }
                }
                TextButton(
                    onClick = onIgnore,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.smart_ignore), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SmartSuggestionLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DetailSmartHintCard(categoryLabel: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.smart_free_hint, categoryLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SmartSuggestionEditDialog(
    document: DocumentDetailUiModel,
    folders: List<FolderItem>,
    proposedFolderName: String?,
    onApply: (String, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(document.id, document.suggestedName) {
        mutableStateOf(document.suggestedName ?: document.displayName)
    }
    var category by remember(document.id, document.category) { mutableStateOf(document.category) }
    var folderName by remember(document.id, proposedFolderName) { mutableStateOf(proposedFolderName) }

    val categoryOptions = listOf(
        "invoice" to stringResource(R.string.category_invoice),
        "receipt" to stringResource(R.string.category_receipt),
        "contract" to stringResource(R.string.category_contract),
        "tax" to stringResource(R.string.category_tax),
        "note" to stringResource(R.string.category_note),
        "medical" to stringResource(R.string.category_medical),
        "bank" to stringResource(R.string.category_bank),
        "other" to stringResource(R.string.category_other)
    )
    val folderOptions = listOf(null to stringResource(R.string.no_folder)) +
        listOfNotNull(proposedFolderName?.let { it to it }) +
        folders.map { it.name to it.name }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.smart_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.rename_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(R.string.smart_category),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categoryOptions) { (key, label) ->
                        FilterChip(
                            selected = category == key,
                            onClick = { category = key },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.smart_folder),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(folderOptions.distinctBy { it.first?.lowercase(Locale.US) ?: "" }) { (key, label) ->
                        FilterChip(
                            selected = folderName == key,
                            onClick = { folderName = key },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onApply(name, category, folderName) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.smart_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
