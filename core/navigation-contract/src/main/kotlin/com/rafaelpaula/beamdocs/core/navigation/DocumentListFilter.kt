package com.rafaelpaula.beamdocs.core.navigation

enum class DocumentListFilter(val routeKey: String) {
    ALL("all"),
    RECENT("recent"),
    UNASSIGNED("unassigned");

    companion object {
        fun fromRouteKey(routeKey: String?): DocumentListFilter? =
            entries.firstOrNull { it.routeKey == routeKey }
    }
}
