package com.rafaelpaula.beamdocs.core.security

interface SensitiveOperationCacheCleaner {
    fun clearReadableCaches(includeExternalScannerCache: Boolean): SensitiveOperationCacheCleanupResult
}

data class SensitiveOperationCacheCleanupResult(
    val deletedFiles: Int,
    val failedDeletes: Int
)
