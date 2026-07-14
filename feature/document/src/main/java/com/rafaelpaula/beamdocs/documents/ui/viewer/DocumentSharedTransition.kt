package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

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
    val activeKey: () -> DocumentSharedKey?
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
    enabled: Boolean
): Modifier = if (enabled) {
    modifier.sharedElement(
        sharedContentState = rememberSharedContentState(key = key),
        animatedVisibilityScope = animatedVisibilityScope
    )
} else {
    modifier
}
