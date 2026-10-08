package com.rafaelpaula.beamdocs.navigation

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Keeps a hidden shell layer composed but inert while [inert].
 *
 * Its Back handlers move to a dispatcher nothing ever presses, so the shell's own
 * Back guard - composed earlier, and therefore lower in the dispatcher - is never
 * overtaken by a screen it hides. When the layer comes back, its handlers register
 * on the real dispatcher again, newest first, as after a fresh composition.
 *
 * The provider always stands at the same place and only its value changes: a
 * branch around [content] would compose the whole layer from scratch on every
 * switch, which is the very loss this layer exists to avoid.
 */
@Composable
internal fun ShellInertLayer(inert: Boolean, content: @Composable () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val inertBackOwner = remember(lifecycleOwner) {
        object : OnBackPressedDispatcherOwner {
            override val onBackPressedDispatcher = OnBackPressedDispatcher()
            override val lifecycle: Lifecycle get() = lifecycleOwner.lifecycle
        }
    }
    val realBackOwner = LocalOnBackPressedDispatcherOwner.current
    val backOwner = if (inert || realBackOwner == null) inertBackOwner else realBackOwner
    CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides backOwner, content = content)
}

/** A hidden, inert layer is not offered to accessibility services either. */
internal fun Modifier.shellInertSemantics(inert: Boolean): Modifier =
    if (inert) clearAndSetSemantics { } else this
