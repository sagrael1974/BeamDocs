package com.rafaelpaula.beamdocs.backup.domain

interface AutoBackupScheduler {
    fun enqueueNewPdf(documentId: Long)
}
