package dev.alllexey.itmoapi.myitmo.requests

import dev.alllexey.itmoapi.core.ItmoApiJson
import dev.alllexey.itmoapi.core.ItmoTransport
import dev.alllexey.itmoapi.core.MyItmoException
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.builtins.ListSerializer

/** Typed MyITMO requests operations (legacy `/api/requests/`): the catalog and forms, submitting and
 * cancelling a request, the user's requests and their PDFs. Uploading files, `file` and `multiple_field`
 * values and the v2 forms are not part of this area.
 */
public interface RequestsApi {
    /** GET /api/requests/my; Summaries of requests belonging to the current user. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getMyRequests(): List<RequestSummary>

    /** GET /api/requests/all; The catalog: request templates grouped by category. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRequestCatalog(): List<RequestCategory>

    /** GET /api/requests/{templateId}; The form of a template: fields, handling units and whether the user
     * can submit it now ([RequestTemplate.userCanApplyNow] with the reason when false).
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRequestTemplate(templateId: Long): RequestTemplate

    /** GET /api/requests/dict/{dictionaryId}; Options of a dictionary field.
     * [fieldId] goes as `field` ([RequestField.fieldId]), [query] as `q` (a text filter), [dependsOn] as `dep`:
     * for a dependent dictionary, the current value of the field [RequestField.dependentFieldId].
     * Each parameter is omitted when null.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRequestDictionary(
        dictionaryId: Long,
        fieldId: Long? = null,
        query: String? = null,
        dependsOn: String? = null,
    ): List<RequestOption>

    /** POST /api/requests/form_update; Recomputes which fields are visible after [changedFieldId] changed.
     * Saves nothing and has no side effects. [currentValues] must hold every field of the template,
     * visible or not, with "" for empty ones; otherwise the server answers HTTP 400 (error code 101),
     * thrown as [MyItmoException.Api]. A null result is returned as no change.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun updateRequestForm(changedFieldId: Long, currentValues: List<RequestFormValue>): RequestFormUpdate

    /** GET /api/requests/my/{requestId}; A submitted request: entered fields, status texts and tag, print files. */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getMyRequest(requestId: Long): RequestDetails

    /** GET /api/requests/my/{requestId}/download; The PDF of the submitted application, as raw bytes.
     * An empty body is [MyItmoException.Empty]. A print file of [RequestDetails.printFiles] is downloaded here
     * too, with [RequestPrintFile.downloadId]: its path is the request id.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun downloadMyRequest(requestId: Long): ByteArray

    /** POST /api/requests/send; Files a request from the template [templateId]. It creates real work for a
     * university office; only [cancelMyRequest] undoes it, and only until the office handles it.
     *
     * [values] are the fields visible now (from [RequestField.shownInitially] and [updateRequestForm]); hidden
     * fields must not be sent. Build them with the [RequestFormValue] companion functions. `file` and
     * `multiple_field` values are not supported: their format was never studied, and a template that requires
     * them cannot be filed with this library. The library does not check [RequestTemplate.userCanApplyNow] or
     * required fields; the server does.
     *
     * Validation errors are [RequestSubmitResult.Invalid], read from `result.error_list` of the error envelope
     * the server answers them with: HTTP 400, `error_code` 112 (checked live). The same list on HTTP 200 or
     * another 4xx except 401 is read too.
     * Other failures throw. After a [MyItmoException.Network] or a 5xx the request may or may not have been
     * filed: check [getMyRequests] before filing again.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun submitRequest(templateId: Long, values: List<RequestFormValue>): RequestSubmitResult

    /** DELETE /api/requests/my/{requestId}; Cancels (withdraws) a submitted request. Irreversible: a new request
     * has to be filed instead. The server allows it while [RequestDetails.requestStatusTag] is neither
     * `processed` nor `rejected`; the library does not check this, a refusal throws [MyItmoException].
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun cancelMyRequest(requestId: Long)
}

internal class RequestsApiImpl(private val transport: ItmoTransport) : RequestsApi {
    override suspend fun getMyRequests(): List<RequestSummary> = transport.result(
        ListSerializer(RequestSummary.serializer()), HttpMethod.Get, "api/requests/my",
    )

    override suspend fun getRequestCatalog(): List<RequestCategory> = transport.result(
        ListSerializer(RequestCategory.serializer()), HttpMethod.Get, "api/requests/all",
    )

    override suspend fun getRequestTemplate(templateId: Long): RequestTemplate = transport.result(
        RequestTemplate.serializer(), HttpMethod.Get, "api/requests/$templateId",
    )

    override suspend fun getRequestDictionary(
        dictionaryId: Long,
        fieldId: Long?,
        query: String?,
        dependsOn: String?,
    ): List<RequestOption> = transport.result(
        ListSerializer(RequestOption.serializer()), HttpMethod.Get, "api/requests/dict/$dictionaryId",
    ) {
        if (fieldId != null) parameter("field", fieldId)
        if (query != null) parameter("q", query)
        if (dependsOn != null) parameter("dep", dependsOn)
    }

    override suspend fun updateRequestForm(changedFieldId: Long, currentValues: List<RequestFormValue>): RequestFormUpdate {
        val body = RequestFormUpdateBody(
            changedFieldId,
            currentValues.map {
                // The site sends field_type for every field except dictionaries.
                val type = it.fieldType.takeIf { type -> type != RequestFieldKind.DICTIONARY.wireValue }
                RequestFormWireValue(it.fieldId.toString(), type, it.value)
            },
        )
        return transport.resultOrNull(RequestFormUpdate.serializer(), HttpMethod.Post, "api/requests/form_update") {
            contentType(ContentType.Application.Json)
            setBody(ItmoApiJson.encodeToString(RequestFormUpdateBody.serializer(), body))
        } ?: RequestFormUpdate()
    }

    override suspend fun getMyRequest(requestId: Long): RequestDetails = transport.result(
        RequestDetails.serializer(), HttpMethod.Get, "api/requests/my/$requestId",
    )

    override suspend fun downloadMyRequest(requestId: Long): ByteArray =
        transport.bytes(HttpMethod.Get, "api/requests/my/$requestId/download")

    override suspend fun submitRequest(templateId: Long, values: List<RequestFormValue>): RequestSubmitResult {
        val body = RequestSendBody(templateId, values.map { RequestSendWireValue(it.fieldId.toString(), it.fieldType, it.value) })
        val answer = transport.resultEvenOnError(
            RequestSendResult.serializer(), HttpMethod.Post, "api/requests/send",
            carried = { it.errorList.isNotEmpty() },
        ) {
            contentType(ContentType.Application.Json)
            setBody(ItmoApiJson.encodeToString(RequestSendBody.serializer(), body))
        } ?: throw MyItmoException.Empty()
        // error_list wins over reqId, as in the reference client itmo-mcp; both at once were never seen.
        if (answer.errorList.isNotEmpty()) return RequestSubmitResult.Invalid(answer.errors)
        return RequestSubmitResult.Submitted(answer.reqId ?: throw MyItmoException.Empty())
    }

    override suspend fun cancelMyRequest(requestId: Long) {
        transport.send(HttpMethod.Delete, "api/requests/my/$requestId")
    }
}
