package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics

/**
 * While [blocked], the content keeps its look but takes no touches and leaves the
 * accessibility tree: something above it owns the interaction for now.
 */
internal fun Modifier.detailInputBlocked(blocked: Boolean): Modifier =
    if (blocked) {
        pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    event.changes.forEach { it.consume() }
                }
            }
        }.clearAndSetSemantics { }
    } else {
        this
    }
