package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheet
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSelectionSheet(
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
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
                .padding(horizontal = BeamUi.sheetHorizontalPadding, vertical = BeamUi.sheetVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            Text(
                text = stringResource(R.string.choose_language),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = BeamUi.space8)
            )
            LanguageOption(stringResource(R.string.language_system), "system", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_en), "en", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_de), "de", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_pl), "pl", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_fr), "fr", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_es), "es", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_it), "it", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_pt), "pt", currentLanguage, onLanguageSelected)
            LanguageOption(stringResource(R.string.language_nl), "nl", currentLanguage, onLanguageSelected)

            Text(
                text = stringResource(R.string.language_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = BeamUi.space8, bottom = BeamUi.space20)
            )
        }
    }
}

@Composable
private fun LanguageOption(
    label: String,
    tag: String,
    currentTag: String,
    onSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.inputHeight)
            .clickable { onSelected(tag) }
            .padding(horizontal = BeamUi.space4, vertical = BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = tag == currentTag, onClick = { onSelected(tag) })
        Spacer(Modifier.width(BeamUi.space12))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
