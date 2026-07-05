package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType

@Composable
internal fun DocumentTypePickerDialog(
    selectedType: DocumentType?,
    onTypeSelected: (DocumentType) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.document_type_picker_title)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = BeamUi.folderSheetListMaxHeight)) {
                items(DocumentTypePickerOptions, key = { it.name }) { type ->
                    DocumentTypeChoiceRow(
                        label = stringResource(type.labelRes()),
                        selected = selectedType == type,
                        icon = Icons.AutoMirrored.Filled.Label,
                        onClick = { onTypeSelected(type) }
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = BeamUi.buttonHeight),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun DocumentTypeChoiceRow(
    label: String,
    selected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = {
            Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        leadingContent = {
            Icon(icon, contentDescription = null)
        },
        trailingContent = {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    )
}

private val DocumentTypePickerOptions = DocumentType.entries
    .filterNot { it == DocumentType.OTHER }

private fun DocumentType.labelRes(): Int = when (this) {
    DocumentType.INVOICE -> R.string.analysis_type_invoice
    DocumentType.RECEIPT -> R.string.analysis_type_receipt
    DocumentType.CONTRACT -> R.string.analysis_type_contract
    DocumentType.INSURANCE -> R.string.analysis_type_insurance
    DocumentType.OFFICIAL_LETTER -> R.string.analysis_type_official_letter
    DocumentType.MEDICAL -> R.string.analysis_type_medical
    DocumentType.BANK -> R.string.analysis_type_bank
    DocumentType.TAX -> R.string.analysis_type_tax
    DocumentType.CAR -> R.string.analysis_type_car
    DocumentType.WORK -> R.string.analysis_type_work
    DocumentType.HOUSING_FEES -> R.string.analysis_type_housing_fees
    DocumentType.NOTE -> R.string.analysis_type_note
    DocumentType.OTHER -> R.string.analysis_type_other
}
