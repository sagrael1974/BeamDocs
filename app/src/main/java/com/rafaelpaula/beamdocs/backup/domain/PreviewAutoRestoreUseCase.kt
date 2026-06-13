package com.rafaelpaula.beamdocs.backup.domain

import android.net.Uri
import com.rafaelpaula.beamdocs.backup.data.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import javax.inject.Inject

class PreviewAutoRestoreUseCase @Inject constructor(
    private val reader: ExternalPdfBackupReader
) {
    suspend operator fun invoke(treeUri: Uri): List<AutoRestorePreview> =
        invoke(OperationalUri.from(treeUri))

    suspend operator fun invoke(treeUri: OperationalUri): List<AutoRestorePreview> =
        reader.previewAutoRestore(treeUri)
}
