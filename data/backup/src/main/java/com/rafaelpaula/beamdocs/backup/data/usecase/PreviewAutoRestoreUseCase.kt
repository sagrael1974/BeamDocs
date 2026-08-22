package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupReader
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import javax.inject.Inject

class PreviewAutoRestoreUseCase @Inject constructor(
    private val reader: ExternalPdfBackupReader
) {
    suspend operator fun invoke(treeUri: OperationalUri): List<AutoRestorePreview> =
        reader.previewAutoRestore(treeUri)
}
