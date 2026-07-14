package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

/** A stable structural identity shared by the tapped Start card and Detail preview. */
data class DocumentSharedContainerKey(
    val documentId: Long,
    val sourceItemKey: String
)

data class DocumentSharedTransitionContext(
    val transitionScope: SharedTransitionScope,
    val visibilityScope: AnimatedVisibilityScope,
    val isTransitionEnabled: (Long) -> Boolean,
    val contentScaleFor: (Long) -> ContentScale?,
    val sourceItemKeyFor: (Long) -> String?
)

val LocalDocumentSharedTransition = staticCompositionLocalOf<DocumentSharedTransitionContext?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.documentSharedContainer(
    documentId: Long,
    contentScale: ContentScale = ContentScale.Crop
): Modifier {
    val context = LocalDocumentSharedTransition.current ?: return this
    if (!context.isTransitionEnabled(documentId)) return this
    val sourceItemKey = context.sourceItemKeyFor(documentId) ?: return this
    return with(context.transitionScope) {
        val sharedContentState = rememberSharedContentState(
            key = DocumentSharedContainerKey(documentId, sourceItemKey)
        )
        sharedBounds(
            sharedContentState = sharedContentState,
            animatedVisibilityScope = context.visibilityScope,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                contentScale = context.contentScaleFor(documentId) ?: contentScale
            )
        )
    }
}

/**
 * Kept as a named host so document shared motion remains isolated from shell,
 * bottom navigation and scan surfaces.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun DocumentsSharedTransitionHost(content: @Composable SharedTransitionScope.() -> Unit) {
    androidx.compose.animation.SharedTransitionLayout(content = content)
}
