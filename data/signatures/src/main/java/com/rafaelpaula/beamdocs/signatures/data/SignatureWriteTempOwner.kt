package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverOwner
import java.io.File
import javax.inject.Inject

/**
 * `cacheDir/sig-write-<nanoTime>.png`, the plaintext PNG older builds of [SignatureRepository]
 * encrypted a signature from. Current builds compress straight into the encrypting stream and never
 * write it (SEC2e3); this stays so the startup sweep still removes one an older build's killed
 * process left behind. `:core:storage` cannot see this module, so the name lives here.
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
