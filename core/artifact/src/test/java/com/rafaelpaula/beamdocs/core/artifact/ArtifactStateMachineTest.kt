package com.rafaelpaula.beamdocs.core.artifact

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtifactStateMachineTest {

    @Test
    fun `declared transitions of ADR-2 are allowed for a document pdf`() {
        val kind = ArtifactKind.DOCUMENT_PDF

        assertApplied(ArtifactState.MIGRATION_PENDING, ArtifactState.REGISTERED, kind)
        assertApplied(ArtifactState.REGISTERED, ArtifactState.AVAILABLE, kind)
        assertApplied(ArtifactState.REGISTERED, ArtifactState.MISSING, kind)
        assertApplied(ArtifactState.AVAILABLE, ArtifactState.MISSING, kind)
        assertApplied(ArtifactState.AVAILABLE, ArtifactState.DELETED, kind)
        assertApplied(ArtifactState.MISSING, ArtifactState.AVAILABLE, kind)
        assertApplied(ArtifactState.MISSING, ArtifactState.DELETED, kind)
    }

    @Test
    fun `missing comes back, because restore and repair bring artifacts back`() {
        assertApplied(ArtifactState.MISSING, ArtifactState.AVAILABLE, ArtifactKind.DOCUMENT_THUMBNAIL)
    }

    @Test
    fun `deleted is terminal for every kind`() {
        ArtifactKind.entries.forEach { kind ->
            assertEquals(emptySet<ArtifactState>(), ArtifactStateMachine.allowedTransitions(ArtifactState.DELETED, kind))
            ArtifactState.entries.filter { it != ArtifactState.DELETED }.forEach { target ->
                assertEquals(
                    "DELETED -> $target must be rejected for $kind",
                    ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.TERMINAL),
                    ArtifactStateMachine.transition(ArtifactState.DELETED, target, kind)
                )
            }
            assertTrue(ArtifactStateMachine.isTerminal(ArtifactState.DELETED))
        }
    }

    @Test
    fun `deletion is reachable from every non terminal state`() {
        ArtifactKind.entries.forEach { kind ->
            nonTerminalStatesFor(kind).forEach { from ->
                assertApplied(from, ArtifactState.DELETED, kind)
            }
        }
    }

    @Test
    fun `expiry applies to staging only`() {
        nonTerminalStatesFor(ArtifactKind.STAGED_PDF)
            .filter { it != ArtifactState.EXPIRED }
            .forEach { from -> assertApplied(from, ArtifactState.EXPIRED, ArtifactKind.STAGED_PDF) }

        listOf(
            ArtifactKind.DOCUMENT_PDF,
            ArtifactKind.DOCUMENT_THUMBNAIL,
            ArtifactKind.DOCUMENT_TEXT_ARTIFACT
        ).forEach { kind ->
            assertEquals(
                ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.EXPIRY_NOT_APPLICABLE),
                ArtifactStateMachine.transition(ArtifactState.AVAILABLE, ArtifactState.EXPIRED, kind)
            )
        }
    }

    @Test
    fun `expired only leaves through cleanup`() {
        assertEquals(
            setOf(ArtifactState.DELETED),
            ArtifactStateMachine.allowedTransitions(ArtifactState.EXPIRED, ArtifactKind.STAGED_PDF)
        )
    }

    @Test
    fun `nothing transitions back into migration pending`() {
        ArtifactKind.entries.forEach { kind ->
            nonTerminalStatesFor(kind)
                .filter { it != ArtifactState.MIGRATION_PENDING }
                .forEach { from ->
                    assertEquals(
                        "$from -> MIGRATION_PENDING must be rejected",
                        ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.NOT_RE_ENTRANT),
                        ArtifactStateMachine.transition(from, ArtifactState.MIGRATION_PENDING, kind)
                    )
                }
        }
    }

    @Test
    fun `migration pending cannot skip straight to available`() {
        assertEquals(
            ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.NOT_ALLOWED),
            ArtifactStateMachine.transition(
                ArtifactState.MIGRATION_PENDING,
                ArtifactState.AVAILABLE,
                ArtifactKind.DOCUMENT_PDF
            )
        )
    }

    @Test
    fun `re-running a pass is not an error`() {
        ArtifactState.entries.forEach { state ->
            assertEquals(
                ArtifactTransitionResult.Unchanged(state),
                ArtifactStateMachine.transition(state, state, ArtifactKind.STAGED_PDF)
            )
        }
    }

    private fun nonTerminalStatesFor(kind: ArtifactKind): List<ArtifactState> =
        ArtifactState.entries
            .filter { it != ArtifactState.DELETED }
            .filter { it != ArtifactState.EXPIRED || kind == ArtifactKind.STAGED_PDF }

    private fun assertApplied(from: ArtifactState, to: ArtifactState, kind: ArtifactKind) {
        assertEquals(
            "$from -> $to must be applied for $kind",
            ArtifactTransitionResult.Applied(to),
            ArtifactStateMachine.transition(from, to, kind)
        )
        assertTrue(to in ArtifactStateMachine.allowedTransitions(from, kind))
    }
}
