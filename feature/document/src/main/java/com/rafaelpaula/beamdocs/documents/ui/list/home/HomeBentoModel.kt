package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.runtime.Immutable
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentDisplayNameResolver
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContext
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.relativeDayOf
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter

/**
 * Start's "Ostatni skan" tile. [document] is what the tile shows and opens: the preview's own model
 * when the scan is among the newest documents, otherwise one built from the bounded projection (no
 * extracted text, file locator or thumbnail). [day] is the same day heading the recent list uses.
 */
@Immutable
data class HomeLatestScan(
    val document: DocumentUiModel,
    val day: DocumentListItem.DateAddedHeader
)

internal fun LatestScanSummary.toHomeLatestScan(
    preview: List<DocumentUiModel>,
    dateContext: DocumentListDateContext
): HomeLatestScan {
    val day = dateContext.localDayOf(createdAt)
    val document = preview.firstOrNull { it.id == id } ?: DocumentUiModel(
        id = id,
        fileName = fileName,
        displayName = DisplayNameFormatter.fromPdfFileName(fileName),
        listTitle = DocumentDisplayNameResolver.storedTitle(DisplayNameFormatter.fromPdfFileName(fileName), nameSource),
        nameSource = nameSource,
        createdAtMillis = createdAt,
        formattedDate = "",
        pageCount = pageCount,
        thumbnailUri = null,
        fileUri = "",
        formattedSize = "",
        ocrStatus = OcrStatus.NONE,
        extractedText = null,
        folderId = folderId,
        folderName = folderName,
        sourceType = SOURCE_TYPE_SCAN
    )
    return HomeLatestScan(
        document = document,
        day = DocumentListItem.DateAddedHeader(day, relativeDayOf(day, dateContext.today))
    )
}

/** What the bento reads; every count is over the whole library, never the preview. */
@Immutable
internal data class HomeBentoData(
    val latestScan: HomeLatestScan?,
    val dueDates: ReminderSummary?,
    val documentCount: Int,
    val unfiledCount: Int
)

internal enum class HomeBentoTile { LastScan, DueDates, OnThisPhone }

/**
 * Which tiles the bento shows and where. A tile with nothing to show is absent, never a zero.
 * [lead] is the tall left tile beside [stack]; without it [stack] runs the full width. [showUnfiled]
 * adds the full-width "bez folderu" row under both.
 */
@Immutable
internal data class HomeBentoPlan(
    val lead: HomeBentoTile?,
    val stack: List<HomeBentoTile>,
    val showUnfiled: Boolean
) {
    val isEmpty: Boolean get() = lead == null && stack.isEmpty() && !showUnfiled
}

/** From this font scale up the bento is one column, so no tile label is squeezed into half a width. */
internal const val HOME_BENTO_SINGLE_COLUMN_FONT_SCALE = 1.5f

internal fun homeBentoPlan(data: HomeBentoData, fontScale: Float): HomeBentoPlan {
    val tiles = buildList {
        if (data.latestScan != null) add(HomeBentoTile.LastScan)
        if (data.dueDates != null && data.dueDates.count > 0) add(HomeBentoTile.DueDates)
        if (data.documentCount > 0) add(HomeBentoTile.OnThisPhone)
    }
    val twoColumns = fontScale < HOME_BENTO_SINGLE_COLUMN_FONT_SCALE &&
        tiles.firstOrNull() == HomeBentoTile.LastScan &&
        tiles.size > 1
    return HomeBentoPlan(
        lead = if (twoColumns) HomeBentoTile.LastScan else null,
        stack = if (twoColumns) tiles.drop(1) else tiles,
        showUnfiled = data.unfiledCount > 0
    )
}
