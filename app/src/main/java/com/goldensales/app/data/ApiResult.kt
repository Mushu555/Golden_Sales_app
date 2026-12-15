package com.goldensales.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

class ApiException(message: String, val status: Int? = null) : Exception(message)

/**
 * Runs an API call and turns failures into readable messages. The services use two
 * error shapes: problem details ("detail") and the sales service's ("message").
 */
suspend fun <T> apiCall(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        Result.failure(ApiException(e.readableMessage(), e.code()))
    } catch (e: IOException) {
        Result.failure(ApiException("Can't reach the server. Check your connection and try again."))
    } catch (e: SerializationException) {
        Result.failure(ApiException("The server sent a response the app could not read."))
    }

private fun HttpException.readableMessage(): String {
    val body = runCatching { response()?.errorBody()?.string() }.getOrNull()
    val fromBody = body?.let {
        runCatching {
            val json = AppJson.parseToJsonElement(it) as JsonObject
            listOf("detail", "message", "error")
                .firstNotNullOfOrNull { key -> json[key]?.jsonPrimitive?.content?.takeIf(String::isNotBlank) }
        }.getOrNull()
    }
    return fromBody ?: when (code()) {
        401 -> "Your session has expired. Please sign in again."
        403 -> "You don't have permission to do that. Ask an admin for access."
        404 -> "Not found."
        in 500..599 -> "The server had a problem. Please try again."
        else -> "Request failed (${code()})."
    }
}
