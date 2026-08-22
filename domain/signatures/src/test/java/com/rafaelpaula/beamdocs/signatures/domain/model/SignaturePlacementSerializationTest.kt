package com.rafaelpaula.beamdocs.signatures.domain.model

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.ObjectStreamClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [SignaturePlacement] is persisted through `SavedStateHandle`, so its serialized
 * shape is a compatibility surface: a placement written before process death must
 * still deserialize afterwards, including across an update that added a field.
 */
class SignaturePlacementSerializationTest {
    @Test
    fun `serial version uid stays pinned to the four-field shape`() {
        // The value the compiler derived before isUserPositioned existed. Changing it
        // makes every placement already sitting in a saved-state bundle unreadable.
        assertEquals(
            -8723685326469518563L,
            ObjectStreamClass.lookup(SignaturePlacement::class.java).serialVersionUID
        )
    }

    @Test
    fun `round-trips through java serialization`() {
        val placement = SignaturePlacement(
            pageIndex = 4,
            xPercent = 0.21f,
            yPercent = 0.63f,
            widthPercent = 0.24f,
            isUserPositioned = true
        )

        assertEquals(placement, roundTrip(placement))
    }

    @Test
    fun `a placement written without the flag comes back untouched by the user`() {
        // Mirrors a bundle written by the previous build: the field is absent from the
        // stream, so Java fills in the boolean default and default sizing may re-size it.
        val restored = roundTrip(
            SignaturePlacement(
                pageIndex = 4,
                xPercent = 0.32f,
                yPercent = 0.72f,
                widthPercent = 0.36f
            )
        )

        assertFalse(restored.isUserPositioned)
        assertEquals(0.36f, restored.widthPercent, 0.0001f)
    }

    @Test
    fun `placements survive inside the per-page map that is actually persisted`() {
        val placements = hashMapOf(
            0 to SignaturePlacement(0, 0.32f, 0.72f, 0.36f),
            4 to SignaturePlacement(4, 0.1f, 0.2f, 0.3f, isUserPositioned = true)
        )

        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(placements) }

        @Suppress("UNCHECKED_CAST")
        val restored = ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use {
            it.readObject() as HashMap<Int, SignaturePlacement>
        }

        assertEquals(placements, restored)
        assertFalse(restored.getValue(0).isUserPositioned)
        assertTrue(restored.getValue(4).isUserPositioned)
    }

    private fun roundTrip(placement: SignaturePlacement): SignaturePlacement {
        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(placement) }
        return ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use {
            it.readObject() as SignaturePlacement
        }
    }
}
