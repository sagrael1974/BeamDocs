package com.rafaelpaula.beamdocs.core.common

/**
 * Generic result wrapper for operations that can succeed or fail.
 */
sealed class Result<out T> {
    data class Success<out T>(val data: T) : Result<T>()
    data class Error(val exception: Throwable, val message: String? = null) : Result<Nothing>()
    data object Loading : Result<Nothing>()
}

/** Executes [block] if this is [Result.Success]. */
inline fun <T> Result<T>.onSuccess(block: (T) -> Unit): Result<T> {
    if (this is Result.Success) block(data)
    return this
}

/** Executes [block] if this is [Result.Error]. */
inline fun <T> Result<T>.onError(block: (Throwable, String?) -> Unit): Result<T> {
    if (this is Result.Error) block(exception, message)
    return this
}
