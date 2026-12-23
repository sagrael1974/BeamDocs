package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Redesign B colour primitives (F1 of the Redesign B foundation). Every role exists once, keyed by
 * its `docs/design.md` -> `redesignB` name, and `RedesignBDesignSyncTest` holds this file equal to
 * `design.md` and to the `redesignB-tokens` dataset in `docs/design.html`.
 *
 * Since F4a the theme switch (`beamThemeValues`) and the snackbar host (`beamSnackbarColors`) read
 * these. A screen renders them only through its `BeamScreenTheme` entry in the screen registry
 * (`BeamScreen.kt`; Start since step 2); every other screen keeps the Quiet Professional palette in
 * `Color.kt`. Values marked `derived (F1)` in
 * `design.md` were chosen against the contrast floors in `RedesignBPaletteContractTest`, not
 * taken from the design canvas.
 */
internal object RedesignBColor {
    /** Light, F1 (sapphire and sunflower). */
    val light: Map<String, Color> = tokenMap(
        "background"                    to 0xFFF2F5FC,
        "bottom-shell-surface"          to 0xFFF2F5FC,
        "surface"                       to 0xFFFFFFFF,
        "surface-lowest"                to 0xFFFFFFFF,
        "surface-bright"                to 0xFFFFFFFF,
        "surface-dim"                   to 0xFFDBE2F2,
        "surface-alt"                   to 0xFFFFFFFF,
        "surface-low"                   to 0xFFE6EBF5,
        "surface-muted"                 to 0xFFE6EBF5,
        "surface-raised"                to 0xFFE6EBF5,
        "surface-high"                  to 0xFFE6EBF5,
        "surface-highest"               to 0xFFDBE2F2,
        "on-surface"                    to 0xFF0B1530,
        "on-surface-variant"            to 0xFF3E4A66,
        "text-sub"                      to 0xFF3E4A66,
        "text-muted"                    to 0xFF556080,
        "text-disabled"                 to 0xFF8A93AD,
        "icon-primary"                  to 0xFF0B1530,
        "icon-secondary"                to 0xFF556080,
        "divider"                       to 0xFFDBE2F2,
        "border-soft"                   to 0xFFDBE2F2,
        "outline-variant"               to 0xFFDBE2F2,
        "outline"                       to 0xFFB4C0DE,
        "outline-strong"                to 0xFF7480A3,
        "primary"                       to 0xFF1D4ED8,
        "primary-pressed"               to 0xFF173EAD,
        "on-primary"                    to 0xFFFFFFFF,
        "primary-label"                 to 0xFF1D4ED8,
        "focused-border"                to 0xFF1D4ED8,
        "fab-container"                 to 0xFF1D4ED8,
        "fab-content"                   to 0xFFFFFFFF,
        "bottom-nav-scan-top"           to 0xFF1D4ED8,
        "bottom-nav-scan-bottom"        to 0xFF1D4ED8,
        "bottom-nav-scan-content"       to 0xFFFFFFFF,
        "primary-container"             to 0xFFD6E2FF,
        "on-primary-container"          to 0xFF0F2B80,
        "secondary"                     to 0xFF3E4A66,
        "on-secondary"                  to 0xFFFFFFFF,
        "secondary-container"           to 0xFFD6E2FF,
        "on-secondary-container"        to 0xFF0F2B80,
        "selected-container"            to 0xFFD6E2FF,
        "on-selected-container"         to 0xFF0F2B80,
        "smart"                         to 0xFF5B4CB0,
        "smart-container"               to 0xFFD6E2FF,
        "success"                       to 0xFF1E7A45,
        "on-success"                    to 0xFFFFFFFF,
        "success-container"             to 0xFFD6F0E0,
        "on-success-container"          to 0xFF0F3D22,
        "warning"                       to 0xFF7A5600,
        "warning-container"             to 0xFFFFD43B,
        "on-warning-container"          to 0xFF3D2E00,
        "badge-deadline-content"        to 0xFF7A5600,
        "overdue-content"               to 0xFF4D3A00,
        "overdue-pill-container"        to 0xFFFFE88A,
        "overdue-pill-content"          to 0xFF4D3A00,
        "overdue-card-outline"          to 0xFFD9AE00,
        "error"                         to 0xFFB3261E,
        "on-error"                      to 0xFFFFFFFF,
        "error-container"               to 0xFFF9DEDC,
        "on-error-container"            to 0xFF410E0B,
        "inverse-surface"               to 0xFF0B1640,
        "inverse-on-surface"            to 0xFFFFFFFF,
        "inverse-primary"               to 0xFF4F8BFF,
        "snackbar-container"            to 0xFF0B1640,
        "snackbar-message"              to 0xFFFFFFFF,
        "snackbar-action"               to 0xFF4F8BFF,
        "snackbar-dismiss"              to 0xFFA9B8E6,
        "scrim"                         to 0xFF0B1640,
        "bottom-nav-container"          to 0xFF0B1640,
        "bottom-nav-content"            to 0xFFA9B8E6,
        "bottom-nav-selected-container" to 0xFF4F8BFF,
        "bottom-nav-selected-content"   to 0xFFFFFFFF,
        "selection-bar-content"         to 0xFFD6E2FF,
        "favorite-star-fill"            to 0xFFE0A100,
        "favorite-star-outline"         to 0xFF7A5600,
        "document-paper"                to 0xFFFFFFFF,
        "last-scan-tile-container"      to 0xFF1D4ED8,
        "last-scan-tile-content"        to 0xFFFFFFFF,
        "favorites-counter-container"   to 0xFFFFD43B,
        "favorites-counter-content"     to 0xFF3D2E00,
        "privacy-hero-container"        to 0xFF0B1640,
        "privacy-hero-tile"             to 0xFFD6E2FF,
        "privacy-hero-title"            to 0xFFFFFFFF,
        "privacy-hero-body"             to 0xFFD6E2FF,
        "lock-gate-background"          to 0xFF0B1640,
        "lock-gate-tile"                to 0xFF1A2A66,
        "lock-gate-icon"                to 0xFFD6E2FF,
        "lock-gate-title"               to 0xFFFFFFFF,
        "lock-gate-body"                to 0xFFC9D4F2,
        "lock-gate-button-container"    to 0xFF4F8BFF,
        "lock-gate-button-content"      to 0xFF0B1640,
        "lock-gate-disabled-content"    to 0xFF8A93AD,
    )

    /** Dark, Granat przygaszony (muted garnet-navy). */
    val dark: Map<String, Color> = tokenMap(
        "background"                    to 0xFF0C0F17,
        "bottom-shell-surface"          to 0xFF0C0F17,
        "surface"                       to 0xFF151924,
        "surface-lowest"                to 0xFF0C0F17,
        "surface-bright"                to 0xFF212739,
        "surface-dim"                   to 0xFF0C0F17,
        "surface-alt"                   to 0xFF151924,
        "surface-low"                   to 0xFF1B2030,
        "surface-muted"                 to 0xFF1B2030,
        "surface-raised"                to 0xFF1B2030,
        "surface-high"                  to 0xFF1B2030,
        "surface-highest"               to 0xFF212739,
        "on-surface"                    to 0xFFE8EBF2,
        "on-surface-variant"            to 0xFFA7AEC2,
        "text-sub"                      to 0xFFA7AEC2,
        "text-muted"                    to 0xFF8F97AD,
        "text-disabled"                 to 0xFF626A80,
        "icon-primary"                  to 0xFFE8EBF2,
        "icon-secondary"                to 0xFF8F97AD,
        "divider"                       to 0xFF252B3A,
        "border-soft"                   to 0xFF252B3A,
        "outline-variant"               to 0xFF252B3A,
        "outline"                       to 0xFF343B4D,
        "outline-strong"                to 0xFF6B7489,
        "primary"                       to 0xFF3D6BF0,
        "primary-pressed"               to 0xFF3359D6,
        "on-primary"                    to 0xFFFFFFFF,
        "primary-label"                 to 0xFF9DB8FF,
        "focused-border"                to 0xFF3D6BF0,
        "fab-container"                 to 0xFF3D6BF0,
        "fab-content"                   to 0xFFFFFFFF,
        "bottom-nav-scan-top"           to 0xFF3D6BF0,
        "bottom-nav-scan-bottom"        to 0xFF3D6BF0,
        "bottom-nav-scan-content"       to 0xFFFFFFFF,
        "primary-container"             to 0xFF1E2C57,
        "on-primary-container"          to 0xFFC9D6F2,
        "secondary"                     to 0xFFA7AEC2,
        "on-secondary"                  to 0xFF0C0F17,
        "secondary-container"           to 0xFF1E2C57,
        "on-secondary-container"        to 0xFFC9D6F2,
        "selected-container"            to 0xFF1E2C57,
        "on-selected-container"         to 0xFFC9D6F2,
        "smart"                         to 0xFFB8ABF5,
        "smart-container"               to 0xFF1E2C57,
        "success"                       to 0xFF7FCF9A,
        "on-success"                    to 0xFF0C0F17,
        "success-container"             to 0xFF1F3A2B,
        "on-success-container"          to 0xFFCDEFD8,
        "warning"                       to 0xFFF2CF5B,
        "warning-container"             to 0xFF3A3216,
        "on-warning-container"          to 0xFFF2CF5B,
        "badge-deadline-content"        to 0xFFF2CF5B,
        "overdue-content"               to 0xFFFFB89C,
        "overdue-pill-container"        to 0xFFFFE88A,
        "overdue-pill-content"          to 0xFF4D3A00,
        "overdue-card-outline"          to 0xFFD9AE00,
        "error"                         to 0xFFF2B8B5,
        "on-error"                      to 0xFF410E0B,
        "error-container"               to 0xFF8C1D18,
        "on-error-container"            to 0xFFF9DEDC,
        "inverse-surface"               to 0xFFE8EBF2,
        "inverse-on-surface"            to 0xFF0B1530,
        "inverse-primary"               to 0xFF1D4ED8,
        "snackbar-container"            to 0xFFE8EBF2,
        "snackbar-message"              to 0xFF0B1530,
        "snackbar-action"               to 0xFF1D4ED8,
        "snackbar-dismiss"              to 0xFF3E4A66,
        "scrim"                         to 0xFF000000,
        "bottom-nav-container"          to 0xFF121726,
        "bottom-nav-content"            to 0xFFA7AEC2,
        "bottom-nav-selected-container" to 0xFF4A66AE,
        "bottom-nav-selected-content"   to 0xFFFFFFFF,
        "selection-bar-content"         to 0xFFC9D6F2,
        "favorite-star-fill"            to 0xFFE0A100,
        "favorite-star-outline"         to 0xFF7A5600,
        "document-paper"                to 0xFFEEF1F8,
        "last-scan-tile-container"      to 0xFF1C2A52,
        "last-scan-tile-content"        to 0xFFFFFFFF,
        "favorites-counter-container"   to 0xFF3D3418,
        "favorites-counter-content"     to 0xFFEBD38A,
        "privacy-hero-container"        to 0xFF1E2C57,
        "privacy-hero-tile"             to 0xFF4A66AE,
        "privacy-hero-title"            to 0xFFE8EBF2,
        "privacy-hero-body"             to 0xFFC9D6F2,
        "lock-gate-background"          to 0xFF0B1640,
        "lock-gate-tile"                to 0xFF1A2A66,
        "lock-gate-icon"                to 0xFFD6E2FF,
        "lock-gate-title"               to 0xFFFFFFFF,
        "lock-gate-body"                to 0xFFC9D4F2,
        "lock-gate-button-container"    to 0xFF4F8BFF,
        "lock-gate-button-content"      to 0xFF0B1640,
        "lock-gate-disabled-content"    to 0xFF8A93AD,
    )

    /** One fixed `(container, ink)` pair per folder, light. */
    val folderLight: Map<String, Pair<Color, Color>> = folderMap(
        "dom"         to (0xFFFFB4A8 to 0xFF4A0E07),
        "finanse"     to (0xFF5FBF72 to 0xFF0B3311),
        "auto"        to (0xFF6FB6F5 to 0xFF062F57),
        "zdrowie"     to (0xFFFFB0D4 to 0xFF5A0B36),
        "praca"       to (0xFFC6BCFF to 0xFF1F1466),
        "gwarancje"   to (0xFF4CC0C0 to 0xFF053F40),
        "bez-folderu" to (0xFFCDD3E0 to 0xFF2C3346),
    )

    /** One fixed `(container, ink)` pair per folder, dark; "bez-folderu" is the unfiled folder. */
    val folderDark: Map<String, Pair<Color, Color>> = folderMap(
        "dom"         to (0xFF3B2A27 to 0xFFE9C0B9),
        "finanse"     to (0xFF26392C to 0xFFB7D9BE),
        "auto"        to (0xFF243447 to 0xFFB9D2EC),
        "zdrowie"     to (0xFF3B2935 to 0xFFE6C2D4),
        "praca"       to (0xFF2E2B43 to 0xFFCCC6EC),
        "gwarancje"   to (0xFF213838 to 0xFFAAD6D6),
        "bez-folderu" to (0xFF262B38 to 0xFFC3C9D8),
    )

    /** Alpha of the modal scrim colour (`scrim`) over the page, light. */
    const val ModalScrimAlphaLight = 0.48f

    /** Alpha of the modal scrim colour (`scrim`) over the page, dark. */
    const val ModalScrimAlphaDark = 0.60f

    private fun tokenMap(vararg entries: Pair<String, Long>): Map<String, Color> {
        val map = entries.associate { (key, argb) -> key to Color(argb) }
        check(map.size == entries.size) { "Duplicate Redesign B colour key" }
        return map
    }

    private fun folderMap(vararg entries: Pair<String, Pair<Long, Long>>): Map<String, Pair<Color, Color>> {
        val map = entries.associate { (name, pair) -> name to (Color(pair.first) to Color(pair.second)) }
        check(map.size == entries.size) { "Duplicate Redesign B folder key" }
        return map
    }
}
