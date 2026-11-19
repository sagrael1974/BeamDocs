package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Keeps the app's image loader configured in one place (T5c).
 *
 * Coil 3 leaves a local file's last-modified time out of its cache key by default, and a readable
 * thumbnail rewritten at the same path then shows the old bitmap. `beamImageLoaderBuilder` turns the
 * key on, and `ScannerApp` provides the singleton from it. A second loader built elsewhere would
 * silently drop the key, so the production files that may name `ImageLoader` or
 * `SingletonImageLoader` are listed here.
 *
 * Limits: "names" means imports it, directly or with the `coil3` wildcard; production sources only
 * (instrumented tests install a loader from the same builder by convention, not by this check).
 */
class ImageLoaderConfigurationSiteTest {

    @Test
    fun onlyTheSharedBuilderAndTheApplicationNameImageLoader() {
        assertEquals(
            "Build image loaders through beamImageLoaderBuilder; a new loader site is decided here.",
            listOf(BUILDER, APPLICATION).sorted(),
            importers(IMAGE_LOADER).sorted(),
        )
    }

    @Test
    fun onlyTheApplicationProvidesTheSingleton() {
        assertEquals(listOf(APPLICATION), importers(SINGLETON_IMAGE_LOADER))
    }

    private fun importers(name: String): List<String> =
        ProductionSourceCorpus.models
            .filter { model -> name in model.imports || COIL_PACKAGE in model.imports }
            .map { it.sourceKey }

    private companion object {
        const val COIL_PACKAGE = "coil3"
        const val IMAGE_LOADER = "$COIL_PACKAGE.ImageLoader"
        const val SINGLETON_IMAGE_LOADER = "$COIL_PACKAGE.SingletonImageLoader"
        const val BUILDER = "core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamImageLoader.kt"
        const val APPLICATION = "app/src/main/java/com/rafaelpaula/beamdocs/ScannerApp.kt"
    }
}
