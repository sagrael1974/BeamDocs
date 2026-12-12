package com.rafaelpaula.beamdocs.documents.ui.list.folders

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.components.BeamFolderSquircle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.folderVisualsOf
import com.rafaelpaula.beamdocs.folders.domain.model.FolderGlyph
import com.rafaelpaula.beamdocs.folders.domain.model.folderGlyphOf
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * G4 of S3-B3a2: the glyph review sheets Rafael judges, drawn by Compose (`captureToImage` of the
 * production `BeamFolderSquircle` with the production mapping `folderVisualsOf`, under the Dokumenty
 * screen's Redesign B theme; never a device screenshot). Fourteen numbered rows: the 13 folder glyphs
 * in the order of the word table, then the archive glyph of `Bez folderu`; each row names the glyph
 * and one synthetic Polish folder name of the table, then the squircle in the six slot tones (archive:
 * neutral only), each on its tone's container as on a tile or hero. The tile sheet (36 dp, glyph
 * 18 dp) is one PNG per mode; the hero sheet (64 dp, glyph 32 dp) is two per mode, rows 1-7 and 8-14,
 * so every page fits the window of `BeamDocs_D1`. Labels are test text, not app strings. The PNGs go to
 * `s3b3a2/captures/` in the test app's external files directory; the host pulls them. Asserts only
 * that each example name gets its row's glyph.
 */
@RunWith(AndroidJUnit4::class)
class FolderGlyphSheetCaptureInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    /** Emptied first, so a pull never mixes in a page of an earlier run. */
    private val out: File by lazy {
        File(context.getExternalFilesDir(null), "s3b3a2/captures").apply {
            deleteRecursively()
            mkdirs()
        }
    }

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var sheet by mutableStateOf(Sheet.Tile)
    private var page by mutableIntStateOf(0)

    @Test
    fun tileAndHeroSheetsLightAndDark() {
        ROWS.filter { it.glyph != null }.forEach { row ->
            check(folderGlyphOf(row.example) == row.glyph) { "row ${row.number}: '${row.example}' gets ${folderGlyphOf(row.example)}" }
        }
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode) {
                BeamScreenTheme(BeamScreen.Folders) { SheetPage() }
            }
        }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { m ->
            capture(m, Sheet.Tile, 0)
            capture(m, Sheet.Hero, 0)
            capture(m, Sheet.Hero, 1)
        }
    }

    private fun capture(m: ThemeMode, s: Sheet, p: Int) {
        composeRule.runOnIdle {
            mode = m
            sheet = s
            page = p
        }
        composeRule.waitForIdle()
        val bitmap = composeRule.onNodeWithTag(SHEET_TAG).captureToImage().asAndroidBitmap()
        val name = "glyphs_${s.label}_${m.name.lowercase()}" + if (s.pages > 1) "_${p + 1}of${s.pages}" else ""
        FileOutputStream(File(out, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun SheetPage() {
        val rows = ROWS.chunked((ROWS.size + sheet.pages - 1) / sheet.pages)[page]
        Column(
            Modifier
                .testTag(SHEET_TAG)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(sheet.rowGap)
        ) {
            Text(
                "S3-B3a2 glyphs · ${sheet.label} ${sheet.size.value.toInt()} / ${sheet.glyphSize.value.toInt()} dp · ${mode.name.lowercase()}" +
                    if (sheet.pages > 1) " · ${page + 1}/${sheet.pages}" else "",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            rows.forEach { row -> if (sheet == Sheet.Tile) TileRow(row) else HeroRow(row) }
        }
    }

    @Composable
    private fun TileRow(row: GlyphRow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(row, Modifier.width(112.dp))
            Cells(row, Sheet.Tile)
        }
    }

    @Composable
    private fun HeroRow(row: GlyphRow) {
        Column {
            Label(row, Modifier.fillMaxWidth(), oneLine = true)
            Spacer(Modifier.size(2.dp))
            Cells(row, Sheet.Hero)
        }
    }

    @Composable
    private fun Label(row: GlyphRow, modifier: Modifier, oneLine: Boolean = false) {
        val color = MaterialTheme.colorScheme.onBackground
        if (oneLine) {
            Text("${row.number}. ${row.name} · ${row.example}", modifier, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        } else {
            Column(modifier) {
                Text("${row.number}. ${row.name}", color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(row.example, color = color, fontSize = 12.sp)
            }
        }
    }

    @Composable
    private fun Cells(row: GlyphRow, s: Sheet) {
        Row(horizontalArrangement = Arrangement.spacedBy(s.cellGap)) {
            val ids: List<Long?> = if (row.glyph == null) listOf(null) else (1L..6L).toList()
            ids.forEach { id ->
                val visuals = folderVisualsOf(id, row.example.takeIf { id != null })
                Box(
                    Modifier.background(visuals.tone.container).padding(s.cellPadding),
                    contentAlignment = Alignment.Center
                ) {
                    BeamFolderSquircle(visuals.tone, visuals.glyph, size = s.size, glyphSize = s.glyphSize)
                }
            }
        }
    }

    private enum class Sheet(
        val label: String,
        val size: Dp,
        val glyphSize: Dp,
        val cellPadding: Dp,
        val cellGap: Dp,
        val rowGap: Dp,
        val pages: Int
    ) {
        Tile("tile", 36.dp, 18.dp, 4.dp, 2.dp, 4.dp, 1),
        Hero("hero", 64.dp, 32.dp, 1.dp, 0.dp, 8.dp, 2)
    }

    private class GlyphRow(val number: Int, val name: String, val example: String, val glyph: FolderGlyph?)

    private companion object {
        const val SHEET_TAG = "glyph-sheet"

        /** The order and example names of the word table; glyph null = the archive of `Bez folderu`. */
        val ROWS = listOf(
            GlyphRow(1, "Receipt", "Faktury", FolderGlyph.Receipt),
            GlyphRow(2, "Contract", "Umowy", FolderGlyph.Contract),
            GlyphRow(3, "Percent", "Podatki", FolderGlyph.Percent),
            GlyphRow(4, "Pencil", "Notatki", FolderGlyph.Pencil),
            GlyphRow(5, "Heart", "Zdrowie", FolderGlyph.Heart),
            GlyphRow(6, "Wallet", "Finanse", FolderGlyph.Wallet),
            GlyphRow(7, "Umbrella", "Ubezpieczenia", FolderGlyph.Umbrella),
            GlyphRow(8, "Envelope", "Pisma urzędowe", FolderGlyph.Envelope),
            GlyphRow(9, "Car", "Samochód", FolderGlyph.Car),
            GlyphRow(10, "Briefcase", "Praca", FolderGlyph.Briefcase),
            GlyphRow(11, "House", "Dom", FolderGlyph.House),
            GlyphRow(12, "Shield with a check", "Gwarancje", FolderGlyph.ShieldCheck),
            GlyphRow(13, "Folder", "Wakacje 2025", FolderGlyph.Folder),
            GlyphRow(14, "Archive", "Bez folderu", null)
        )
    }
}
