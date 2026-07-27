package com.rafaelpaula.beamdocs.documents.ui.list

import java.time.Instant
import java.time.ZoneId
internal const val HOME_RECENT_PREVIEW_LIMIT = 6
internal const val RECENT_LIMIT = 10

enum class QuickFilter {
    ToSign,
    Unfiled,
    Recent,
    ThisMonth,
    Receipts,
    Invoices
}

internal fun applyQuickFilter(
    documents: List<DocumentUiModel>,
    filter: QuickFilter?,
    nowMillis: Long
): List<DocumentUiModel> {
    if (filter == null) return documents
    if (filter == QuickFilter.Recent) {
        return documents
            .sortedByDescending { it.createdAtMillis }
            .take(RECENT_LIMIT)
    }
    return documents.filter { document ->
        document.matchesQuickFilter(filter, nowMillis)
    }
}

private fun DocumentUiModel.matchesQuickFilter(filter: QuickFilter, nowMillis: Long): Boolean {
    return when (filter) {
        QuickFilter.ToSign -> requiresSignature && !isSignedCopy
        QuickFilter.Unfiled -> folderId == null
        QuickFilter.Receipts -> category == "receipt"
        QuickFilter.Invoices -> category == "invoice"
        QuickFilter.Recent -> true
        QuickFilter.ThisMonth -> isInCurrentMonth(createdAtMillis, nowMillis)
    }
}

private fun isInCurrentMonth(createdAtMillis: Long, nowMillis: Long): Boolean {
    val zoneId = ZoneId.systemDefault()
    val nowMonth = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().withDayOfMonth(1)
    val createdMonth = Instant.ofEpochMilli(createdAtMillis).atZone(zoneId).toLocalDate().withDayOfMonth(1)
    return nowMonth == createdMonth
}
