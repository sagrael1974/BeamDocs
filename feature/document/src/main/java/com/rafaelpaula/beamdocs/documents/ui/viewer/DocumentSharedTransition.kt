package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned

/** The only document surface permitted to take part in shared motion. */
enum class DocumentSharedElement {
    Thumbnail
}

/**
 * Identifies one concrete thumbnail instance, not merely a document.
 *
 * The same document can be visible in multiple list sections or destinations;
 * source entry and item identities keep those instances from being matched.
 */
data class DocumentSharedKey(
    val documentId: Long,
    val sourceEntryId: String,
    val sourceItemKey: String,
    val element: DocumentSharedElement = DocumentSharedElement.Thumbnail
)

data class DocumentSharedTransitionContext(
    val transitionScope: SharedTransitionScope,
    val visibilityScope: AnimatedVisibilityScope,
    val sourceKeyFor: (Long) -> DocumentSharedKey,
    val activeKey: () -> DocumentSharedKey?,
    val onSourceThumbnailBoundsChanged: ((DocumentSharedKey, Boolean) -> Unit)? = null
)

val LocalDocumentSharedTransition = staticCompositionLocalOf<DocumentSharedTransitionContext?> { null }

/**
 * Kept as a named host so document shared motion remains isolated from shell,
 * bottom navigation and scan surfaces.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun DocumentsSharedTransitionHost(content: @Composable SharedTransitionScope.() -> Unit) {
    androidx.compose.animation.SharedTransitionLayout(content = content)
}

/**
 * Applies shared motion to a thumbnail only when it is the explicitly active
 * origin. Card text, metadata and surrounding card layout never receive this
 * modifier.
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
