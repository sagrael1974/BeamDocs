package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfPageWarmupCoordinator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** App-owned Android lookup for the feature's context-free document warm-up boundary. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PdfPageWarmupCoordinatorEntryPoint {
    fun pdfPageWarmupCoordinator(): PdfPageWarmupCoordinator
}

object PdfPageWarmupCoordinatorEntryPoints {
    fun from(context: Context): PdfPageWarmupCoordinator =
        EntryPointAccessors
            .fromApplication(context.applicationContext, PdfPageWarmupCoordinatorEntryPoint::class.java)
            .pdfPageWarmupCoordinator()
}
