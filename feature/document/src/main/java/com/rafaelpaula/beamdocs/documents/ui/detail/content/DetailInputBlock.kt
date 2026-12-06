package com.rafaelpaula.beamdocs.documents.ui.detail.content

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput

/**
 * A touch shield over its siblings in this [BoxScope]: it lies on top of them, so no touch
 * reaches them at all — not even a control that reacts to an already consumed press, which a
 * modifier on their parent cannot stop. It has no semantics of its own; the content under it
 * leaves the accessibility tree separately.
 */
@Composable
internal fun BoxScope.DetailTouchShield() {
    Box(Modifier.matchParentSize().pointerInput(Unit) { consumeEveryPointerEvent() })
}

private suspend fun PointerInputScope.consumeEveryPointerEvent() {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        }
    }
}
