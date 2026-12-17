package dev.alllexey.itmoapi.core

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.request
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.Url
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.http.takeFrom
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Builds an isolated, injectable client without logging or shared token state. */
public fun createItmoHttpClient(engine: HttpClientEngine): HttpClient = HttpClient(engine) {
    expectSuccess = false
    install(ContentNegotiation) { json(ItmoApiJson) }
}

/** Shared area implementation dependency: one configured client and one base URL. */
internal class ItmoTransport(internal val client: HttpClient, private val baseUrl: Url) {
    private fun hasNetworkCause(failure: Throwable): Boolean {
        val seen = mutableSetOf<Throwable>()
        var current: Throwable? = failure
        while (current != null && seen.add(current)) {
            if (isNetworkFailure(current)) return true
            current = current.cause
        }
        return false
    }

    /** A `result` payload of the standard envelope; a missing or null one is [MyItmoException.Empty]. */
    suspend fun <T : Any> result(
        payload: KSerializer<T>,
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): T = resultOrNull(payload, method, path, configure) ?: throw MyItmoException.Empty()

    /** A `result` payload where the server answers success with null for "none". */
    suspend fun <T : Any> resultOrNull(
        payload: KSerializer<T>,
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): T? = execute(ResultResponse.serializer(payload), method, path, configure).result

    /** Like [resultOrNull], but for a `result` the server may also send with an error. An answer with HTTP 2xx
     * or 4xx other than 401 whose envelope `result` decodes as [payload] and passes [carried] is returned whatever
     * its status and `error_code`, the way the sport refusal on HTTP 400 is read; any other answer maps to
     * [MyItmoException]s exactly as in [resultOrNull].
     */
    suspend fun <T : Any> resultEvenOnError(
        payload: KSerializer<T>,
        method: HttpMethod,
        path: String,
        carried: (T) -> Boolean,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): T? {
        val (status, body) = exchange(method, path, configure) { it.bodyAsText() }
        val tree = parseTree(body)
        if (status in 200..299 || status in 400..499 && status != 401) {
            val value = (tree as? JsonObject)?.get("result")?.let { decodeOrNull(payload, it) }
            if (value != null && carried(value)) return value
        }
        throwOnFailure(status, tree)
        if (tree == null) throw MyItmoException.Decode()
        val envelope = decodeOrNull(ResultResponse.serializer(payload), tree) ?: throw MyItmoException.Decode()
        return envelope.result
    }

    /** Null when [tree] does not decode as [deserializer]; parser causes are dropped, as in [MyItmoException.Decode]. */
    private fun <T : Any> decodeOrNull(deserializer: DeserializationStrategy<T>, tree: JsonElement): T? = try {
        ItmoApiJson.decodeFromJsonElement(deserializer, tree)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    /** A write whose `result` has no stable shape: only the envelope's success matters. */
    suspend fun send(method: HttpMethod, path: String, configure: HttpRequestBuilder.() -> Unit = {}) {
        resultElement(method, path, configure)
    }

    /** The raw `result` of a successful envelope, null when absent or null; the caller reads it leniently. */
    suspend fun resultElement(
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): JsonElement? = execute(ResultResponse.serializer(JsonElement.serializer().nullable), method, path, configure).result

    /** A `data` payload of the schedule envelope. */
    suspend fun <T : Any> data(
        payload: KSerializer<T>,
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): T = execute(DataResponse.serializer(payload), method, path, configure).unwrap()

    /** A `response` payload of an external service such as the QR pass; null when the service sends none. */
    suspend fun <T : Any> responseOrNull(
        payload: KSerializer<T>,
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): T? = execute(SimpleResponse.serializer(payload), method, path, configure).response

    /** A binary body such as a PDF, returned as is. A JSON error envelope (any status, or a 2xx body
     * declared as JSON) maps to the same [MyItmoException]s as the JSON calls; an empty 2xx body is
     * [MyItmoException.Empty].
     */
    suspend fun bytes(method: HttpMethod, path: String, configure: HttpRequestBuilder.() -> Unit = {}): ByteArray {
        val (status, response) = exchange(method, path, configure) { it.contentType() to it.bodyAsBytes() }
        val (contentType, body) = response
        val success = status in 200..299
        if (!success || contentType?.match(ContentType.Application.Json) == true) {
            throwOnFailure(status, parseTree(body.decodeToString()))
        }
        if (body.isEmpty()) throw MyItmoException.Empty()
        return body
    }

    /** Like [result], but an unsuccessful status whose body is a JSON object is first offered to [refusal]: a
     * non-null value it returns is the answer of the call, null keeps the usual [MyItmoException]. A successful
     * payload goes through [success]. For an endpoint that sends a domain refusal with an error status; [refusal]
     * must only compare server text with known values and never copy it into what it returns.
     */
    suspend fun <T : Any, R : Any> resultOrRefusal(
        payload: KSerializer<T>,
        method: HttpMethod,
        path: String,
        refusal: (status: Int, body: JsonObject) -> R?,
        success: (T) -> R,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): R {
        val (status, body) = exchange(method, path, configure) { it.bodyAsText() }
        val tree = parseTree(body)
        if (status !in 200..299 && tree is JsonObject) refusal(status, tree)?.let { return it }
        val response = decode(ResultResponse.serializer(payload), status, tree)
        return success(response.result ?: throw MyItmoException.Empty())
    }

    /** Like [send], but an unsuccessful status whose body is a JSON object is first offered to [refusal], as in
     * [resultOrRefusal]; a successful envelope answers [success].
     */
    suspend fun <R : Any> sendOrRefusal(
        method: HttpMethod,
        path: String,
        refusal: (status: Int, body: JsonObject) -> R?,
        success: R,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): R {
        val (status, body) = exchange(method, path, configure) { it.bodyAsText() }
        val tree = parseTree(body)
        if (status !in 200..299 && tree is JsonObject) refusal(status, tree)?.let { return it }
        decode(ResultResponse.serializer(JsonElement.serializer().nullable), status, tree)
        return success
    }

    suspend fun <T> execute(
        deserializer: DeserializationStrategy<T>,
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit = {},
    ): T {
        val (status, body) = exchange(method, path, configure) { it.bodyAsText() }
        return decode(deserializer, status, parseTree(body))
    }

    /** Throws for a failure, then decodes the successful body. */
    private fun <T> decode(deserializer: DeserializationStrategy<T>, status: Int, tree: JsonElement?): T {
        throwOnFailure(status, tree)
        if (tree == null) throw MyItmoException.Decode()
        return try {
            ItmoApiJson.decodeFromJsonElement(deserializer, tree)
        } catch (_: SerializationException) {
            throw MyItmoException.Decode()
        } catch (_: IllegalArgumentException) {
            throw MyItmoException.Decode()
        }
    }

    /** Sends one request and reads its body; engine failures become [MyItmoException]s. */
    private suspend fun <R> exchange(
        method: HttpMethod,
        path: String,
        configure: HttpRequestBuilder.() -> Unit,
        read: suspend (HttpResponse) -> R,
    ): Pair<Int, R> {
        try {
            val response = client.request {
                this.method = method
                url {
                    takeFrom(baseUrl)
                    appendPathSegments(path.trimStart('/'))
                }
                configure()
            }
            return response.status.value to read(response)
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: MyItmoException) {
            throw failure
        } catch (failure: Exception) {
            if (hasNetworkCause(failure)) throw MyItmoException.Network(failure)
            // Non-I/O engine/plugin failures can also contain request data.
            throw MyItmoException.Decode()
        }
    }

    private fun parseTree(body: String): JsonElement? = try {
        ItmoApiJson.parseToJsonElement(body)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    /** An error envelope, then 401 and other unsuccessful statuses. */
    private fun throwOnFailure(status: Int, tree: JsonElement?) {
        val envelope = tree as? JsonObject
        val resultCode = (envelope?.get("error_code") as? JsonPrimitive)?.intOrNull
        val errorCode = resultCode ?: (envelope?.get("code") as? JsonPrimitive)?.intOrNull
        if (errorCode != null && errorCode != 0) {
            val messageField = if (resultCode != null) "error_message" else "message"
            val serverMessage = (envelope?.get(messageField) as? JsonPrimitive)?.takeIf { it.isString }?.content
            throw MyItmoException.Api(status, errorCode, serverMessage)
        }
        if (status == 401) throw MyItmoException.Auth(status)
        if (status !in 200..299) throw MyItmoException.Http(status)
    }
}
