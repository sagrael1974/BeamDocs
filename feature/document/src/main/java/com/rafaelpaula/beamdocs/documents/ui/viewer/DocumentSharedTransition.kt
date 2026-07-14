package com.rafaelpaula.beamdocs.documents.ui.viewer

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

data class DocumentSharedTransitionContext(
    val transitionScope: SharedTransitionScope,
    val visibilityScope: AnimatedVisibilityScope,
    val isTransitionEnabled: (Long) -> Boolean,
    val contentScaleFor: (Long) -> ContentScale?,
    val sourceItemKeyFor: (Long) -> String?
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
