package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import org.junit.Assert.assertTrue

/**
 * What TalkBack can reach: a placed node with no hidden ancestor. A faded-out shell layer is not
 * placed, and a layer that is still fading carries `hideFromAccessibility`; both must count as gone.
 */
internal fun SemanticsNode.isAccessible(): Boolean {
    if (!layoutInfo.isPlaced) return false
    var node: SemanticsNode? = this
    while (node != null) {
        if (node.config.contains(SemanticsProperties.HideFromAccessibility)) return false
        node = node.parent
    }
    return true
}

internal fun SemanticsNodeInteractionsProvider.accessibleTabCount(selectedOnly: Boolean = false): Int =
    onAllNodes(
        SemanticsMatcher("an accessible tab") { node ->
            node.config.getOrNull(SemanticsProperties.Role) == Role.Tab &&
                (!selectedOnly || node.config.getOrNull(SemanticsProperties.Selected) == true)
        }
    ).fetchSemanticsNodes().count { it.isAccessible() }

internal fun SemanticsNodeInteractionsProvider.assertNoAccessibleNode(contentDescription: String) {
    val reachable = onAllNodes(hasContentDescription(contentDescription))
        .fetchSemanticsNodes()
        .filter { it.isAccessible() }
    assertTrue("'$contentDescription' is still reachable: $reachable", reachable.isEmpty())
}

internal fun SemanticsNodeInteraction.assertHasButtonRole(): SemanticsNodeInteraction =
    assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
