package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.HomeDocumentCard
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.documentCardTitleForDisplay
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A wrapped name never starts a line with its segment separator: across a sweep of card widths
 * the separator stays at the end of the line before it (found on A065 as "Versorgung" /
 * "· Rechnung").
 */
@RunWith(AndroidJUnit4::class)
class DocumentCardTitleWrapInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun noLineOfAWrappedNameStartsWithTheSeparator() {
        var cardWidth by mutableStateOf(MinWidth.dp)
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density = base.density, fontScale = 1f)) {
                ScannerAppTheme {
                    Box(modifier = Modifier.width(cardWidth)) {
                        HomeDocumentCard(
                            document = document(),
                            callbacks = DocumentCardCallbacks(onClick = {}, onLongClick = {}, onAction = {})
                        )
                    }
                }
            }
        }

        val shown = documentCardTitleForDisplay(Name)
        val wrappedWidths = mutableListOf<Int>()
        val offenders = mutableListOf<String>()
        for (width in MinWidth..MaxWidth step 2) {
            cardWidth = width.dp
            composeRule.waitForIdle()
            val layout = textLayout(shown)
            if (layout.lineCount < 2) continue
            wrappedWidths += width
            (1 until layout.lineCount).forEach { line ->
                val start = shown.substring(layout.getLineStart(line)).trimStart()
                if (start.startsWith(Separator)) offenders += "${width}dp line $line: '$start'"
            }
        }

        assertTrue("the sweep never wrapped the name", wrappedWidths.isNotEmpty())
        assertTrue("a line starts with the separator: $offenders", offenders.isEmpty())
    }

    private fun textLayout(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private fun document() = DocumentUiModel(
        id = 1L,
        fileName = "invoice.pdf",
        displayName = Name,
        formattedDate = "1. Jan 2026",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "file:///invoice.pdf",
        formattedSize = "1 MB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        folderName = "Rechnungen",
        folderId = 7L,
        isSignedCopy = false,
        isFavorite = false
    )

    private companion object {
        val Separator = Char(0xB7)
        val Name = "Nordwind Stadtwerke Versorgung $Separator Rechnung"
        const val MinWidth = 280
        const val MaxWidth = 440
    }
}
