package com.rafaelpaula.beamdocs.core.ui.components

import android.content.Context
import coil3.imageLoader
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.size.Size

/**
 * Loads [thumbnailUri] into Coil's memory cache at its original size, ahead of a
 * slot larger than the one that last drew it.
 *
 * [BeamThumbnail] caches the file under the same key, but sampled down to its own
 * size, and a larger slot cannot reuse a sampled bitmap smaller than itself - it
 * decodes from disk instead. Stored thumbnails are small, so the original size is
 * cached; that entry also serves the smaller slots. Used on a list row tap so the
 * Detail opening placeholder has the page on its first frame (measured 2026-10-09:
 * without it, the first entry after a process start drew an empty page for two
 * frames of the slide).
 */
fun warmUpThumbnailAtOriginalSize(context: Context, thumbnailUri: String?): Disposable? =
    thumbnailUri?.let { uri ->
        context.imageLoader.enqueue(
            ImageRequest.Builder(context)
                .data(uri)
                .size(Size.ORIGINAL)
                .build()
        )
    }
