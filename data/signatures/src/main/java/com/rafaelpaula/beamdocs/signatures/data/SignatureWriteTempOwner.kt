package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverOwner
import java.io.File
import javax.inject.Inject

/**
 * `cacheDir/sig-write-<nanoTime>.png`, the plaintext PNG [SignatureRepository] encrypts a signature
 * from. Its writer wipes it in a `finally`; this names it for the startup sweep of a killed
 * process's leftovers. `:core:storage` cannot see this module, so the name lives here.
 */
class SignatureWriteTempOwner @Inject constructor() : ProcessLeftoverOwner {
    override fun directoryIn(cacheDir: File): File = cacheDir

    override fun isLeftoverName(fileName: String): Boolean = PATTERN.matches(fileName)

    internal companion object {
        fun newFile(cacheDir: File, nanoTime: Long): File = File(cacheDir, "$PREFIX$nanoTime.png")

        private const val PREFIX = "sig-write-"
        private val PATTERN = Regex("$PREFIX-?[0-9]+\\.png")
    }
}
