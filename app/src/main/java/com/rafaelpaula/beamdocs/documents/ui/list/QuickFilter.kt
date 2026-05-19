package com.rafaelpaula.beamdocs.documents.ui.list

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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
        QuickFilter.Recent -> folderId == null && isRecent(createdAtMillis, nowMillis)
        QuickFilter.ThisMonth -> isInCurrentMonth(createdAtMillis, nowMillis)
    }
}

private fun isRecent(createdAtMillis: Long, nowMillis: Long): Boolean {
    val now = Instant.ofEpochMilli(nowMillis)
    val createdAt = Instant.ofEpochMilli(createdAtMillis)
    return createdAt.isAfter(now.minus(7, ChronoUnit.DAYS))
}

private fun isInCurrentMonth(createdAtMillis: Long, nowMillis: Long): Boolean {
    val zoneId = ZoneId.systemDefault()
    val nowMonth = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().withDayOfMonth(1)
    val createdMonth = Instant.ofEpochMilli(createdAtMillis).atZone(zoneId).toLocalDate().withDayOfMonth(1)
    return nowMonth == createdMonth
}
