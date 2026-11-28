package com.rafaelpaula.beamdocs.signatures.data

import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverOwner
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SignaturesBindingModule {
    @Binds
    @Singleton
    abstract fun bindSignatureRepository(
        impl: SignatureRepository
    ): com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository

    @Binds
    @Singleton
    abstract fun bindPdfSigningRepository(
        impl: PdfSigningRepository
    ): com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository

    @Binds
    @Singleton
    abstract fun bindDocumentRevisionRepository(
        impl: DocumentRevisionSigningRepository
    ): com.rafaelpaula.beamdocs.signatures.domain.repository.DocumentRevisionRepository

    @Binds
    @Singleton
    abstract fun bindDocumentEditingBaseAccess(
        impl: DerivedEditingBaseProvider
    ): com.rafaelpaula.beamdocs.documents.domain.repository.DocumentEditingBaseAccess

    @Binds
    abstract fun bindCommittedLayoutSource(impl: CommittedLayoutReader): CommittedLayoutSource

    @Binds
    abstract fun bindCommittedPageLayoutQuery(
        impl: CommittedLayoutReader
    ): com.rafaelpaula.beamdocs.documents.domain.repository.CommittedPageLayoutQuery

    @Binds
    abstract fun bindSignatureFieldTextRecognizer(impl: MlKitSignatureFieldTextRecognizer): SignatureFieldTextRecognizer

    @Binds
    abstract fun bindEditingBaseWriter(impl: PageLayoutEditingBaseWriter): EditingBaseWriter

    @Binds
    @IntoSet
    abstract fun bindSignatureWriteTempOwner(impl: SignatureWriteTempOwner): ProcessLeftoverOwner

    @Binds
    abstract fun bindRevisionPublisher(impl: DefaultRevisionPublisher): RevisionPublisher

    @Binds
    abstract fun bindCommittedRevisionSource(impl: DefaultCommittedRevisionSource): CommittedRevisionSource

    @Binds
    abstract fun bindRevisionRenderer(impl: PdfRevisionRenderer): RevisionRenderer

    @Binds
    abstract fun bindTextStampMeasurer(
        impl: TextStampRenderer
    ): com.rafaelpaula.beamdocs.signatures.domain.render.TextStampMeasurer

    @Binds
    abstract fun bindTextStampPreviewRenderer(
        impl: TextStampRenderer
    ): com.rafaelpaula.beamdocs.signatures.domain.render.TextStampPreviewRenderer
}
