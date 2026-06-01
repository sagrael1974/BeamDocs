package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentTypeModelClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.LiteRtDocumentTypeModelClassifier
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DocumentTypeModelBindingModule {

    @Binds
    @Singleton
    abstract fun bindDocumentTypeModelClassifier(
        impl: LiteRtDocumentTypeModelClassifier
    ): DocumentTypeModelClassifier
}
