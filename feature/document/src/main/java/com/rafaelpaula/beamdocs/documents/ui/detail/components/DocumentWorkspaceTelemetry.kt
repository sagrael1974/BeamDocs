package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onPlaced

internal fun Modifier.documentWorkspaceTelemetry(
    onPlaced: () -> Unit,
    onFirstDraw: () -> Unit
): Modifier {
    var firstDrawLogged = false
    return this
        .onPlaced { onPlaced() }
        .drawWithContent {
            drawContent()
            if (!firstDrawLogged) {
                firstDrawLogged = true
                onFirstDraw()
            }
        }
}
