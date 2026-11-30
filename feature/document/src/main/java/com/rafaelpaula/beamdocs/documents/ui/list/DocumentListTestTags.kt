package com.rafaelpaula.beamdocs.documents.ui.list

/** Stable semantics tags for selection-mode geometry and accessibility QA. */
object DocumentListTestTags {
    const val TopBar = "documents_top_bar"
    const val SearchField = "documents_search_field"
    const val SearchOverlay = "documents_search_overlay"
    const val Section = "documents_section"
    const val Sort = "documents_sort"
    const val List = "documents_list"
    const val HomeRecentCard = "home_recent_document_card"
    const val HomeSearchField = "home_search_field"
    const val HomeBento = "home_bento"
    const val HomeTileLastScan = "home_tile_last_scan"
    const val HomeTileDueDates = "home_tile_due_dates"
    const val HomeTileOnThisPhone = "home_tile_on_this_phone"
    const val HomeTileUnfiled = "home_tile_unfiled"
    const val HomeLoadingSkeleton = "home_loading_skeleton"
    const val HomeLoadingSkeletonRow = "home_loading_skeleton_row"
    const val EmptyStateMotif = "documents_empty_state_motif"

    fun card(documentId: Long): String = "document_card_$documentId"
}
