package com.mealfit.data.network

import java.io.IOException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

suspend fun <T> apiCall(block: suspend () -> T): Outcome<T> = try {
    Outcome.Ok(block())
} catch (e: HttpException) {
    Outcome.Err(DataError.Http(e.code()))
} catch (e: SerializationException) {
    Outcome.Err(DataError.Parse)
} catch (e: IOException) {
    Outcome.Err(DataError.Network)
} catch (e: Exception) {
    Outcome.Err(DataError.Unknown(e))
}
