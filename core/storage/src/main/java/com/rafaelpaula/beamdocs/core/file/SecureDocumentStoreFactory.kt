package com.rafaelpaula.beamdocs.core.file

import android.content.Context

object SecureDocumentStoreFactory {
    fun create(context: Context): SecureDocumentStore =
        EncryptedSecureDocumentStore(
            context = context.applicationContext,
            pdfFileManager = PdfFileManager(context.applicationContext),
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
        )
}
