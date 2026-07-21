package com.rafaelpaula.beamdocs.core.navigation

enum class DocumentListOrigin(val routeKey: String) {
    Start("start"),
    Folders("folders"),
    Favorites("favorites");

    companion object {
        fun fromRouteKey(routeKey: String?): DocumentListOrigin? =
            entries.firstOrNull { it.routeKey == routeKey }
    }
}
