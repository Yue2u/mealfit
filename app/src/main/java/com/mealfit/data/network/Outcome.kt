package com.mealfit.data.network

/**
 * Single error model for every data source, so the UI can decide what to show
 * without knowing whether the failure came from Retrofit, the serializer or the disk.
 */
sealed interface DataError {
    data object Network : DataError
    data class Http(val code: Int) : DataError
    data object Parse : DataError
    data class Unknown(val throwable: Throwable) : DataError
}

sealed interface Outcome<out T> {
    data class Ok<T>(val value: T) : Outcome<T>
    data class Err(val error: DataError) : Outcome<Nothing>
}

inline fun <T> Outcome<T>.onOk(block: (T) -> Unit): Outcome<T> {
    if (this is Outcome.Ok) block(value)
    return this
}

inline fun <T> Outcome<T>.onErr(block: (DataError) -> Unit): Outcome<T> {
    if (this is Outcome.Err) block(error)
    return this
}
