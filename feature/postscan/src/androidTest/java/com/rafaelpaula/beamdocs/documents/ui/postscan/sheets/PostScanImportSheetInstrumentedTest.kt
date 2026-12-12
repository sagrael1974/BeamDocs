package com.rafaelpaula.beamdocs.documents.ui.postscan.sheets

import android.content.res.Configuration
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSheetDecision
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSheetInput
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class PostScanImportSheetInstrumentedTest(private val language: String, private val fontScale: Float) {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun applyingTheFolderHasNoNameFieldOrNameDecision() {
        val config = Configuration(composeRule.activity.resources.configuration).apply {
            setLocales(LocaleList(Locale.forLanguageTag(language)))
        }
        val resources = composeRule.activity.createConfigurationContext(config).resources
        val context = object : ContextWrapper(composeRule.activity) {
            override fun getResources() = resources
        }
        var savedName: String? = null
        var nameDecision: PostScanSheetDecision? = null
        var folderId: Long? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides config,
                LocalResources provides resources,
                LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                ScannerAppTheme {
                    Box(Modifier.fillMaxSize()) {
                    PostScanSmartSuggestionSheet(
                        PostScanSmartSheetInput(null, "Rechnungen", "My manual name", null, false, false,
                            proposedFolderId = 8L, allowsNameSuggestion = false),
                        listOf(FolderItem(8L, "Rechnungen", 0L)),
                        PostScanSmartSheetActions(onConfirm = { name, decision, folder ->
                            savedName = name; nameDecision = decision; folderId = folder.folderId
                        }, onReject = {}, onDismiss = {})
                    )
                    }
                }
            }
        }
        composeRule.onNodeWithText(context.getString(R.string.review_document_name_label)).assertDoesNotExist()
        // P2-AC7: the B name card (label "Nazwa" inside) is not drawn for an import either.
        composeRule.onNodeWithText(context.getString(R.string.post_scan_name_label), useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(context.getString(R.string.post_scan_name_label)).assertDoesNotExist()
        composeRule.onNodeWithText("My manual name").assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.smart_postscan_sheet_body)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.smart_apply)).performScrollTo()
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        if (dir != null) {
            val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                ?: error("Unable to capture the visible sheet")
            File(dir, "import-sheet-$language-$fontScale.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        composeRule.onNodeWithText(context.getString(R.string.smart_apply)).performClick()
        composeRule.runOnIdle {
            assertEquals("My manual name", savedName)
            assertEquals(PostScanSheetDecision.None, nameDecision)
            assertEquals(8L, folderId)
        }
    }

    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}-{1}")
        fun sizes() = listOf(arrayOf<Any>("pl", 1f), arrayOf<Any>("pl", 1.5f), arrayOf<Any>("pl", 2f),
            arrayOf<Any>("de", 1f), arrayOf<Any>("de", 1.5f), arrayOf<Any>("de", 2f))
    }
}
