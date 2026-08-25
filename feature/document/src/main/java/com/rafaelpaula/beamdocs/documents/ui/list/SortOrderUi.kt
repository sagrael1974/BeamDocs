package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.core.ui.R

@StringRes
internal fun SortOrder.labelRes(): Int = when (this) {
    SortOrder.DATE_DESC -> R.string.sort_date_desc
    SortOrder.DATE_ASC -> R.string.sort_date_asc
    SortOrder.DOCUMENT_DATE_DESC -> R.string.sort_document_date_desc
    SortOrder.DOCUMENT_DATE_ASC -> R.string.sort_document_date_asc
    SortOrder.NAME_ASC -> R.string.sort_name_asc
    SortOrder.NAME_DESC -> R.string.sort_name_desc
    SortOrder.PAGE_COUNT_DESC -> R.string.sort_page_count
}
