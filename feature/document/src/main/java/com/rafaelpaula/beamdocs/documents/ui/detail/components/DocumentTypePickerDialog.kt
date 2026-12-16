package com.rafaelpaula.beamdocs.documents.ui.detail.components

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel

@Composable
internal fun DocumentTypePickerDialog(
    selectedType: DocumentType?,
    onTypeSelected: (DocumentType) -> Unit,
    onDismiss: () -> Unit
) {
    BeamDialog(
        title = stringResource(R.string.document_type_picker_title),
        onDismissRequest = onDismiss
    ) {
        LazyColumn(modifier = Modifier.heightIn(max = BeamUi.folderSheetListMaxHeight)) {
            items(DocumentTypePickerOptions, key = { it.name }) { type ->
                DocumentTypeChoiceRow(
                    label = stringResource(type.labelRes()),
                    selected = selectedType == type,
                    icon = BeamIcons.Document,
                    onClick = { onTypeSelected(type) }
                )
            }
        }
    }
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
                    imageVector = BeamIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        // The row sits on the dialog surface; its own default container would
        // paint a second surface colour behind every choice.
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    )
}

private val DocumentTypePickerOptions = DocumentType.entries
    .filterNot { it == DocumentType.OTHER }

/**
 * The type a document is filed as, as the picker preselects it: the stored analysis type, else the type
 * whose category the document is in. Null for a missing or unrecognised stored value.
 */
internal fun DocumentDetailUiModel.currentDocumentType(): DocumentType? =
    analysisType
        ?.let { typeName -> DocumentType.entries.firstOrNull { it.name == typeName } }
        ?: category?.let { categoryKey ->
            DocumentType.entries.firstOrNull { it.categoryKey == categoryKey }
        }

/** The label the picker shows for [type]; a missing or unrecognised type reads as "other". */
internal fun documentTypeLabelRes(type: DocumentType?): Int = (type ?: DocumentType.OTHER).labelRes()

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
