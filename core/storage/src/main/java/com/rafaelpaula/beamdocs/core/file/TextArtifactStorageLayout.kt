package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the encrypted OCR text artifacts live, for the sweeps that read owners out of file names.
 *
 * Split out so those sweeps are testable without a [Context]: production derives the directory
 * from `filesDir`, tests hand it a temporary one.
 */
interface TextArtifactStorageLayout {
    /**
     * Directory holding encrypted OCR text artifacts. The sweeps reach these files by listing this
     * directory and reading the owner out of each name, never by following a value out of the
     * database.
     */
    fun textArtifactDir(): File
}

@Singleton
class AndroidTextArtifactStorageLayout @Inject constructor(
    @ApplicationContext private val context: Context
) : TextArtifactStorageLayout {

    override fun textArtifactDir(): File =
        File(context.filesDir, SecureTextArtifactNaming.DIRECTORY)
}
