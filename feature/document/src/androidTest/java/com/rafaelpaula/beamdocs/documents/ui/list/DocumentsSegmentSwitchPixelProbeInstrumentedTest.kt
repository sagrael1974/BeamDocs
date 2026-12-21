package com.rafaelpaula.beamdocs.documents.ui.list

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsSegmentSwitch
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M1-AC7 pixel probe: the Dokumenty pill switch alone, in the B look, at a fixed size, with
 * synthetic counts, captured by Compose in five states and written as PNG files to the test
 * package's external files folder (`ac7/`). The same file runs before and after the extraction of
 * the switch into `core:ui`; the before/after comparison happens outside the test. Self-contained:
 * it reads no golden image and asserts only that each capture has the fixed size.
 */
@RunWith(AndroidJUnit4::class)
class DocumentsSegmentSwitchPixelProbeInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class ProbeState(
        val name: String,
        val mode: ThemeMode,
        val selected: DocumentsSegment = DocumentsSegment.All,
        val documentCount: Int? = 1234,
        val folderCount: Int? = 56,
        val enabled: Boolean = true
    )

    @Test
    fun captureTheSwitchInFiveStates() {
        val states = listOf(
            ProbeState("light", ThemeMode.LIGHT),
            ProbeState("dark", ThemeMode.DARK),
            ProbeState("light-folders", ThemeMode.LIGHT, selected = DocumentsSegment.Folders),
            ProbeState("light-disabled", ThemeMode.LIGHT, enabled = false),
            ProbeState("light-nullcounts", ThemeMode.LIGHT, documentCount = null, folderCount = null)
        )
        var current by mutableStateOf(states.first())
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList("pl-PL"))) {
                ScannerAppTheme(themeMode = current.mode) {
                    BeamScreenTheme(BeamScreen.Folders) {
                        Box(
                            modifier = Modifier
                                .testTag(PROBE_TAG)
                                .size(width = 360.dp, height = 96.dp)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(16.dp)
                        ) {
                            DocumentsSegmentSwitch(
                                selected = current.selected,
                                documentCount = current.documentCount,
                                folderCount = current.folderCount,
                                enabled = current.enabled,
                                onSelect = {},
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
        val out = File(composeRule.activity.getExternalFilesDir(null), "ac7").apply {
            deleteRecursively()
            mkdirs()
        }
        val expectedWidth = (360 * composeRule.density.density).toInt()
        states.forEach { state ->
            composeRule.runOnIdle { current = state }
            composeRule.waitForIdle()
            val bitmap = composeRule.onNodeWithTag(PROBE_TAG).captureToImage().asAndroidBitmap()
            assertTrue("${state.name}: width ${bitmap.width}", kotlin.math.abs(bitmap.width - expectedWidth) <= 1)
            File(out, "${state.name}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private companion object {
        const val PROBE_TAG = "ac7-switch-probe"
    }
}
