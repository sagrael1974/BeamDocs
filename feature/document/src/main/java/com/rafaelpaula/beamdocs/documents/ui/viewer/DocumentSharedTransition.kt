package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedKey

/**
 * Applies shared motion to a thumbnail only when it is the explicitly active
 * origin. Card text, metadata and surrounding card layout never receive this
 * modifier.
 *
 * The shared-motion vocabulary itself - [DocumentSharedKey], its context and the
 * host - lives in `:ui:document-contract`, because the app shell drives the
 * transition and must not reach into this feature to do so.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun SharedTransitionScope.documentSharedThumbnail(
    modifier: Modifier,
    key: DocumentSharedKey,
    animatedVisibilityScope: AnimatedVisibilityScope,
    enabled: Boolean,
    onSourceBoundsChanged: ((DocumentSharedKey, Boolean) -> Unit)? = null
): Modifier {
    DisposableEffect(key) {
        onDispose { onSourceBoundsChanged?.invoke(key, false) }
    }

    val trackedModifier = modifier.then(
        if (onSourceBoundsChanged == null) {
            Modifier
        } else {
            Modifier.onGloballyPositioned { coordinates ->
                onSourceBoundsChanged(key, coordinates.size.width > 0 && coordinates.size.height > 0)
            }
        }
    )

    return if (enabled) {
        trackedModifier.sharedElement(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = animatedVisibilityScope
        )
    } else {
        trackedModifier
    }
}
