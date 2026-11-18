package com.rafaelpaula.beamdocs.navigation

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

/**
 * Keeps a hidden shell layer composed but inert while [inert].
 *
 * The shell's own Back guard is composed earlier, and therefore lower, so a screen
 * the layer hides must never overtake it. Back reaches the layer by two paths, and
 * both are closed while inert:
 * - Compose `BackHandler` (activity 1.12+) registers on the nearest
 *   `NavigationEventDispatcher`. The layer owns a child dispatcher of the real one,
 *   disabled while inert, so its handlers stay registered but receive nothing;
 *   on reveal the dispatcher is enabled again and the same handlers answer. They
 *   keep their original registration: unlike the legacy path below, their order
 *   against handlers registered on the parent while the layer was hidden is not
 *   re-established as after a fresh composition. Without a real dispatcher above
 *   it (a bare test host), the child stands alone and nothing presses it.
 * - Legacy `OnBackPressedCallback`s registered through
 *   [LocalOnBackPressedDispatcherOwner] move to a dispatcher nothing ever presses.
 *   When the layer comes back they register on the real dispatcher again, newest
 *   first, as after a fresh composition.
 *
 * The providers always stand at the same place and only their values change: a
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
    val parentNavigationEventOwner = LocalNavigationEventDispatcherOwner.current
    val navigationEventOwner = remember(parentNavigationEventOwner) {
        val parent = parentNavigationEventOwner?.navigationEventDispatcher
        val dispatcher = if (parent != null) NavigationEventDispatcher(parent) else NavigationEventDispatcher()
        dispatcher.isEnabled = !inert
        object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = dispatcher
        }
    }
    // Applied with the composition, as the legacy owner swap is. The library's
    // rememberNavigationEventDispatcherOwner(enabled) flips it from a LaunchedEffect,
    // which leaves a Back event a frame to reach the hidden layer.
    SideEffect { navigationEventOwner.navigationEventDispatcher.isEnabled = !inert }
    DisposableEffect(navigationEventOwner) {
        onDispose { navigationEventOwner.navigationEventDispatcher.dispose() }
    }
    CompositionLocalProvider(
        LocalOnBackPressedDispatcherOwner provides backOwner,
        LocalNavigationEventDispatcherOwner provides navigationEventOwner,
        content = content
    )
}

/** A hidden, inert layer is not offered to accessibility services either. */
internal fun Modifier.shellInertSemantics(inert: Boolean): Modifier =
    if (inert) clearAndSetSemantics { } else this
