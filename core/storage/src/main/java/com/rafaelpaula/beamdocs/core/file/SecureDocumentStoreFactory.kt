package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import java.time.Clock
import kotlin.time.TimeSource

object SecureDocumentStoreFactory {
    fun create(context: Context, clock: Clock, monotonic: TimeSource.WithComparableMarks): SecureDocumentStore =
        EncryptedSecureDocumentStore(
            context = context.applicationContext,
            pdfFileManager = PdfFileManager(context.applicationContext, clock = clock),
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            clock = clock,
            monotonic = monotonic
        )
}
