package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.BuildConfig
import com.rafaelpaula.beamdocs.core.ocr.OcrTextExtractor
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.AndroidPdfScanEnhancer
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.AndroidScanPdfOptimizer
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationPolicy
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentIntelligenceAnalyzer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentLanguageDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GlobalOcrTextEntityDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityDetectorRegistry
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.PolishOcrTextEntityDetector
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.ocr.data.AndroidMlKitLanguageDetector
import com.rafaelpaula.beamdocs.ocr.data.AndroidPreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.ocr.data.OcrManager
import com.rafaelpaula.beamdocs.ocr.data.worker.OcrFlowObserver
import com.rafaelpaula.beamdocs.ocr.data.worker.TimberOcrFlowObserver
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * OCR, document intelligence and scan post-processing. Split in two because a
 * Dagger object module cannot carry `@Binds`: [OcrScanProvidersModule] builds the
 * values, [OcrScanModule] binds the contracts.
 */
@Module
@InstallIn(SingletonComponent::class)
object OcrScanProvidersModule {

    @Provides
    @Singleton
    fun provideOcrTextEntityDetectorRegistry(
        globalDetector: GlobalOcrTextEntityDetector,
        polishDetector: PolishOcrTextEntityDetector
    ): OcrTextEntityDetectorRegistry =
        OcrTextEntityDetectorRegistry(
            globalDetectors = listOf(globalDetector),
            countrySpecificDetectors = mapOf("PL" to listOf(polishDetector))
        )

    @Provides
    @Singleton
    fun provideScanPdfOptimizationPolicy(): ScanPdfOptimizationPolicy =
        ScanPdfOptimizationPolicy(
            enabled = BuildConfig.DEBUG && BuildConfig.SCAN_PDF_OPTIMIZATION_ENABLED
        )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class OcrScanModule {

    @Binds
    @Singleton
    abstract fun bindOcrTextExtractor(
        impl: OcrManager
    ): OcrTextExtractor

    @Binds
    @Singleton
    abstract fun bindPreSaveHeaderRecognizer(
        impl: AndroidPreSaveHeaderRecognizer
    ): PreSaveHeaderRecognizer

    @Binds
    @Singleton
    abstract fun bindDocumentLanguageDetector(
        impl: AndroidMlKitLanguageDetector
    ): DocumentLanguageDetector

    @Binds
    @Singleton
    abstract fun bindPdfScanEnhancer(
        impl: AndroidPdfScanEnhancer
    ): PdfScanEnhancer

    @Binds
    @Singleton
    abstract fun bindScanPdfOptimizer(
        impl: AndroidScanPdfOptimizer
    ): ScanPdfOptimizer

    @Binds
    @Singleton
    abstract fun bindOcrFlowObserver(
        impl: TimberOcrFlowObserver
    ): OcrFlowObserver

    @Binds
    @Singleton
    abstract fun bindDocumentIntelligenceAnalyzer(
        impl: DocumentAnalyzer
    ): DocumentIntelligenceAnalyzer
}
