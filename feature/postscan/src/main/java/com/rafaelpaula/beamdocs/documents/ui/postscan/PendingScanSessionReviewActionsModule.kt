package com.rafaelpaula.beamdocs.documents.ui.postscan

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class PendingScanSessionReviewActionsModule {
    @Binds
    abstract fun bindPendingScanSessionDiscarder(
        useCase: DiscardPendingScanSessionUseCase
    ): PendingScanSessionDiscarder

    @Binds
    abstract fun bindPendingScanSessionReviewCompleter(
        useCase: CompletePendingScanSessionReviewUseCase
    ): PendingScanSessionReviewCompleter

    @Binds
    abstract fun bindFinalizedPendingScanDocumentVerifier(
        useCase: VerifyFinalizedPendingScanDocumentUseCase
    ): FinalizedPendingScanDocumentVerifier
}
