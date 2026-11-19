package com.rafaelpaula.beamdocs.core.ui.components

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.request.addLastModifiedToFileCacheKey

/**
 * The one place the app's image loader is configured. The application's singleton and every test
 * that installs a loader start from this builder.
 *
 * A readable thumbnail copy can be rewritten at the same path (rebuilt after a cleanup or TTL
 * delete), so a local file's cache key carries its last-modified time: a new mtime misses the
 * memory cache and reads the new file. Coil 2 did this by default; Coil 3 needs it switched on.
 */
fun beamImageLoaderBuilder(context: PlatformContext): ImageLoader.Builder =
    ImageLoader.Builder(context)
        .addLastModifiedToFileCacheKey(true)
