package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When the signature sources are tiles and when rows (`opcje-b-subpages` P3-AC3, `wypelnij-b-okna`), at the edges. */
class SignatureSourceOptionsFitTest {

    @Test
    fun `three options share one row and four stand two by two`() {
        assertEquals(3, signatureSourceColumns(3))
        assertEquals(2, signatureSourceColumns(4))
    }

    @Test
    fun `one label too wide for its tile turns all three into rows`() {
        // (320 - 2 * 10) / 3 = 100 a tile; 8 at each side and 1 for rounding leave 83.
        assertTrue(signatureSourceTilesFit(listOf(40.dp, 83.dp, 50.dp), columns = 3, available = 320.dp))
        assertFalse(signatureSourceTilesFit(listOf(40.dp, 84.dp, 50.dp), columns = 3, available = 320.dp))
        assertFalse(signatureSourceTilesFit(listOf(40.dp, 83.dp, 50.dp), columns = 3, available = 317.dp))
    }

    @Test
    fun `four options have half the width each`() {
        // (320 - 10) / 2 = 155 a tile; 8 at each side and 1 for rounding leave 138.
        assertTrue(signatureSourceTilesFit(listOf(40.dp, 138.dp, 50.dp, 60.dp), columns = 2, available = 320.dp))
        assertFalse(signatureSourceTilesFit(listOf(40.dp, 139.dp, 50.dp, 60.dp), columns = 2, available = 320.dp))
    }
}
