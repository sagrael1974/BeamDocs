package com.rafaelpaula.beamdocs.signatures.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * SEC2e: the signature write temp names itself for the startup sweep. The sweep of this family on
 * a real directory runs in `:app` (`ProcessLeftoverOwnerBindingTest`), which sees every owner.
 */
class SignatureWriteTempOwnerTest {

    private val owner = SignatureWriteTempOwner()
    private val cacheDir = File("cache")

    @Test
    fun `the write temp name is the name the owner recognises, in the cache root`() {
        assertTrue(owner.isLeftoverName(SignatureWriteTempOwner.newFile(cacheDir, 123_456_789L).name))
        assertTrue(owner.isLeftoverName(SignatureWriteTempOwner.newFile(cacheDir, -42L).name))
        assertEquals(cacheDir, SignatureWriteTempOwner.newFile(cacheDir, 1L).parentFile)
        assertEquals(cacheDir, owner.directoryIn(cacheDir))
    }

    @Test
    fun `foreign names are not the owner's`() {
        listOf(
            "photo.png",
            "sig-write-.png",
            "sig-write-12.png.tmp",
            "sig-write-abc.png",
            "xsig-write-12.png",
            "sig-write-12.jpg",
            "default_signature.png"
        ).forEach { name -> assertFalse(name, owner.isLeftoverName(name)) }
    }
}
