package com.rafaelpaula.beamdocs.core.file

import android.content.Context
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleaner
import com.rafaelpaula.beamdocs.core.security.SensitiveOperationCacheCleanupResult
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidSensitiveOperationCacheCleaner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val firstPagePreviewCache: PdfFirstPagePreviewCache
) : SensitiveOperationCacheCleaner {

    override fun clearReadableCaches(includeExternalScannerCache: Boolean): SensitiveOperationCacheCleanupResult {
        var deleted = 0
        var failed = 0

        firstPagePreviewCache.clearMemoryNow()

        sensitiveCacheDirs(includeExternalScannerCache).forEach { dir ->
            val result = dir.deleteContentsSafely()
            deleted += result.deletedFiles
            failed += result.failedDeletes
        }

        context.cacheDir.listFiles()
            ?.filter(File::isFile)
            ?.filter { file -> file.isSensitiveTextArtifactTemp() }
            ?.forEach { file ->
                if (file.delete()) {
                    deleted += 1
                } else {
                    failed += 1
                }
            }

        return SensitiveOperationCacheCleanupResult(
            deletedFiles = deleted,
            failedDeletes = failed
        )
    }

    private fun sensitiveCacheDirs(includeExternalScannerCache: Boolean): List<File> =
        buildList {
            add(File(context.cacheDir, READABLE_DOCUMENT_CACHE_DIR))
            add(File(context.cacheDir, READABLE_THUMBNAIL_CACHE_DIR))
            add(File(context.cacheDir, FIRST_PAGE_PREVIEW_CACHE_DIR))
            if (includeExternalScannerCache) {
                add(File(context.cacheDir, MLKIT_DOCUMENT_SCANNER_CACHE_DIR))
            }
        }

    private fun File.deleteContentsSafely(): SensitiveOperationCacheCleanupResult {
        if (!exists() || !isDirectory) return SensitiveOperationCacheCleanupResult(0, 0)
        val root = canonicalFile
        var deleted = 0
        var failed = 0

        walkBottomUp()
            .filter { file -> file != this }
            .forEach { file ->
                if (!file.isInside(root)) {
                    failed += 1
                    return@forEach
                }
                val wasFile = file.isFile
                if (file.delete()) {
                    if (wasFile) deleted += 1
                } else {
                    failed += 1
                }
            }

        return SensitiveOperationCacheCleanupResult(deleted, failed)
    }

    private fun File.isInside(root: File): Boolean {
        val rootPath = root.path
        val filePath = canonicalFile.path
        return filePath == rootPath || filePath.startsWith(rootPath + File.separator)
    }

    private fun File.isSensitiveTextArtifactTemp(): Boolean =
        name.endsWith(".bdtxt.plain", ignoreCase = true) ||
            (name.contains(".bdtxt-", ignoreCase = true) && name.endsWith(".txt", ignoreCase = true))

    private companion object {
        const val READABLE_DOCUMENT_CACHE_DIR = "SecureDocumentRead"
        const val READABLE_THUMBNAIL_CACHE_DIR = "SecureThumbnailRead"
        const val FIRST_PAGE_PREVIEW_CACHE_DIR = "FirstPagePreviewCache"
        const val MLKIT_DOCUMENT_SCANNER_CACHE_DIR = "mlkit_docscan_ui_client"
    }
}
