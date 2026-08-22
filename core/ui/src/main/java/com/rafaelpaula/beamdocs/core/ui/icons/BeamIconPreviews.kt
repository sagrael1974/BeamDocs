package com.rafaelpaula.beamdocs.core.ui.icons

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme

@Preview(name = "Beam icons / light", showBackground = true)
@Composable
private fun BeamIconLightPreview() = BeamIconPreview(ThemeMode.LIGHT)

@Preview(name = "Beam icons / dark", showBackground = true)
@Composable
private fun BeamIconDarkPreview() = BeamIconPreview(ThemeMode.DARK)

@Composable
private fun BeamIconPreview(themeMode: ThemeMode) {
    ScannerAppTheme(themeMode = themeMode) {
        val colors = BeamColors.current
        val samples = listOf(
            IconPreviewSample("Primary", BeamIcons.Folder, colors.primary),
            IconPreviewSample("Secondary", BeamIcons.FolderPlus, colors.textSub),
            IconPreviewSample("Disabled", BeamIcons.Document, colors.textMuted.copy(alpha = 0.38f)),
            IconPreviewSample("Active", BeamIcons.HomeActive, colors.primary),
            IconPreviewSample("Inactive", BeamIcons.MoreVertical, colors.textSub),
            IconPreviewSample("Action", BeamIcons.Scan, colors.primary),
            IconPreviewSample("PDF", BeamIcons.PdfDocument, colors.text),
            IconPreviewSample("Searchable PDF", BeamIcons.SearchableDocument, colors.text),
            IconPreviewSample("Import", BeamIcons.Import, colors.text),
            IconPreviewSample("Export", BeamIcons.Export, colors.text),
            IconPreviewSample("Share", BeamIcons.Share, colors.text),
            IconPreviewSample("Print", BeamIcons.Print, colors.text),
            IconPreviewSample("Edit", BeamIcons.Edit, colors.text),
            IconPreviewSample("Delete", BeamIcons.Delete, colors.text),
            IconPreviewSample("Signature", BeamIcons.Signature, colors.text),
            IconPreviewSample("OCR", BeamIcons.Ocr, colors.text),
            IconPreviewSample("Backup", BeamIcons.Backup, colors.text),
            IconPreviewSample("Restore", BeamIcons.Restore, colors.text),
            IconPreviewSample("Archive", BeamIcons.Archive, colors.text),
            IconPreviewSample("Lock", BeamIcons.Lock, colors.text),
            IconPreviewSample("Unlock", BeamIcons.Unlock, colors.text),
            IconPreviewSample("Warning", BeamIcons.Warning, colors.badgePendingContent),
            IconPreviewSample("Error", BeamIcons.Error, colors.danger),
            IconPreviewSample("Success", BeamIcons.Success, colors.success),
            IconPreviewSample("Processing", BeamIcons.Processing, colors.badgeProcessingContent),
            IconPreviewSample("Add", BeamIcons.Add, colors.text),
            IconPreviewSample("Minus", BeamIcons.Minus, colors.text),
            IconPreviewSample("External", BeamIcons.External, colors.text),
            IconPreviewSample("Back", BeamIcons.Back, colors.text),
            IconPreviewSample("Forward", BeamIcons.Forward, colors.text),
            IconPreviewSample("Chevron left", BeamIcons.ChevronLeft, colors.text),
            IconPreviewSample("Chevron right", BeamIcons.ChevronRight, colors.text),
            IconPreviewSample("Chevron up", BeamIcons.ChevronUp, colors.text),
            IconPreviewSample("Chevron down", BeamIcons.ChevronDown, colors.text),
            IconPreviewSample("Close", BeamIcons.Close, colors.text),
            IconPreviewSample("Copy", BeamIcons.Copy, colors.text),
            IconPreviewSample("Check", BeamIcons.Check, colors.text),
            IconPreviewSample("Sparkle", BeamIcons.Sparkle, colors.text),
            IconPreviewSample("Theme", BeamIcons.Theme, colors.text),
            IconPreviewSample("Language", BeamIcons.Language, colors.text),
            IconPreviewSample("Bug", BeamIcons.Bug, colors.text),
            IconPreviewSample("Info", BeamIcons.Info, colors.text),
            IconPreviewSample("Policy", BeamIcons.Policy, colors.text),
            IconPreviewSample("Filter", BeamIcons.Filter, colors.text),
            IconPreviewSample("Sort", BeamIcons.Sort, colors.text),
            IconPreviewSample("Reorder", BeamIcons.Reorder, colors.text),
            IconPreviewSample("Selection", BeamIcons.Selection, colors.text)
        )
        Surface(color = colors.bg) {
            Column(
                modifier = Modifier.padding(BeamUi.space16),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                samples.forEach { sample ->
                    BeamIconPreviewRow(sample = sample, labelColor = colors.text)
                }
            }
        }
    }
}

@Composable
private fun BeamIconPreviewRow(sample: IconPreviewSample, labelColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        Text(sample.label, color = labelColor)
        listOf(16.dp, 20.dp, 24.dp).forEach { size ->
            Icon(
                imageVector = sample.icon,
                contentDescription = null,
                tint = sample.tint,
                modifier = Modifier
                    .size(size)
                    .align(Alignment.CenterVertically)
            )
        }
    }
}

private data class IconPreviewSample(
    val label: String,
    val icon: ImageVector,
    val tint: Color
)
