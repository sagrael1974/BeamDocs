package com.rafaelpaula.beamdocs.backup.domain

import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import javax.inject.Inject

class PreviewAutoRestoreUseCase @Inject constructor(
    private val reader: ExternalPdfBackupReader
) {
    suspend operator fun invoke(treeUri: Uri): List<AutoRestorePreview> =
        reader.previewAutoRestore(treeUri)
}
