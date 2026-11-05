package com.rafaelpaula.beamdocs.core.file

import java.io.File

/** A [TextArtifactStorageLayout] over a temporary directory, shared by the text-artifact sweeps' tests. */
internal class FakeLayout(private val textArtifactDir: File) : TextArtifactStorageLayout {
    override fun textArtifactDir(): File = textArtifactDir
}
