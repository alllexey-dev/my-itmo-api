package dev.alllexey.itmoapi.myitmo.requests

import dev.alllexey.itmoapi.core.ItmoApiJson
import dev.alllexey.itmoapi.core.ItmoTransport
import dev.alllexey.itmoapi.core.MyItmoException
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.parameter
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.builtins.ListSerializer

/** Typed MyITMO requests operations (legacy `/api/requests/`): the catalog and forms, uploading files,
 * submitting and cancelling a request, the user's requests, their PDFs and files, and the list of v2 forms.
 * The v2 forms themselves (SurveyJS schemas) and filing them are not part of this area.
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
     *
     * The site asks again with the typed text as [query] on every keystroke, so large dictionaries (people,
     * students, events) are searched on the server and one answer may be only a first page. For a `dictionary`
     * sub-field of a `multiple_field`, pass [RequestSubField.dictionary] as [dictionaryId], the `multiple_field`'s
     * own [RequestField.fieldId] as [fieldId] and the value of the top-level field [RequestSubField.dependsId] as
     * [dependsOn], as the site's code does.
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
     * fields must not be sent. Build them with the [RequestFormValue] companion functions. A `file` field takes
     * the name of a file stored first with [uploadRequestFile] ([RequestFormValue.file]); a `multiple_field`
     * takes its blocks as JSON text ([RequestFormValue.blocks]). Both encodings are known only from the site's
     * code: no request with them was filed live. The library does not check [RequestTemplate.userCanApplyNow]
     * or required fields; the server does.
     *
     * Validation errors are [RequestSubmitResult.Invalid], read from `result.error_list` of the error envelope
     * the server answers them with: HTTP 400, `error_code` 112 (checked live). The same list on HTTP 200 or
     * another 4xx except 401 is read too. Errors of single blocks of a `multiple_field` are
     * [RequestFieldError.blockErrors] (known only from the site's code).
     * Other failures throw. After a [MyItmoException.Network] or a 5xx the request may or may not have been
     * filed: check [getMyRequests] before filing again.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun submitRequest(templateId: Long, values: List<RequestFormValue>): RequestSubmitResult

    /** POST /api/requests/upload; Stores a file for a `file` field or a `file` sub-field of a `multiple_field`
     * and returns its server name ([RequestUploadedFile.name]) for [RequestFormValue.file] or
     * [RequestFormValue.blocks]. Known only from the site's code, never called live.
     *
     * Sent as `multipart/form-data` with one part `file` holding [bytes], with [fileName] as the part's file
     * name and [contentType] (a MIME type such as `application/pdf`) as its type, as a browser sends a chosen
     * file. Nothing binds the upload to a template or field, and it files nothing: the name only takes effect in
     * [submitRequest]. The server's size and type limits are not known; templates state them only as text in
     * [RequestField.fieldNote]. Whether a stored name expires is not known either.
     *
     * A non-zero `error_code` throws [MyItmoException.Api]; a success without a name is [MyItmoException.Empty].
     * After a [MyItmoException.Network] the file may or may not be stored; uploading again is harmless.
     * [fileName] and [contentType] must not contain line breaks ([IllegalArgumentException]).
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun uploadRequestFile(
        bytes: ByteArray,
        fileName: String,
        contentType: String = "application/octet-stream",
    ): RequestUploadedFile

    /** GET /api/requests/file/{fileId}; A file attached to a template ([RequestTemplate.templateFiles], a sample
     * or an instruction), as raw bytes; [fileId] is [RequestTemplateFile.fileId]. Known only from the site's code,
     * which links the file this way. Errors map as in [downloadMyRequest]; an empty body, which the server is
     * reported to send for an unknown id, is [MyItmoException.Empty]. A [fileId] that is empty or has an empty,
     * `.` or `..` path segment is an [IllegalArgumentException].
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun downloadRequestTemplateFile(fileId: String): ByteArray

    /** GET /api/requests/files/my/{data}; The file attached to a `file` field of a submitted request, as raw
     * bytes; [data] is [RequestEnteredField.data] of that field, [RequestEnteredField.fileName] its name. Known
     * only from the site's code: a `file` field seen live had no `data`, and then there is nothing to download.
     * [data] goes into the path as the site puts it, a `/` in it separating path segments. Errors map as in
     * [downloadMyRequest]; an empty body is [MyItmoException.Empty]. A [data] that is empty or has an empty, `.`
     * or `..` path segment is an [IllegalArgumentException].
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun downloadMyRequestFile(data: String): ByteArray

    /** GET /api/requests/v2/forms; The v2 request forms by category. v2 forms are a separate catalog that
     * [getRequestCatalog] does not include; the site shows both. The shape was read live once; open a form on the
     * site by its [RequestV2Form.alias]. Only this list is modelled: the SurveyJS schema of a form
     * (`GET /api/requests/v2/forms/{alias}`), its dictionaries and prefills, filing (`POST /api/requests/v2/requests`)
     * and the user's v2 requests are not part of this library.
     */
    @Throws(MyItmoException::class, CancellationException::class)
    public suspend fun getRequestFormsV2(): List<RequestV2Category>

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

    override suspend fun uploadRequestFile(bytes: ByteArray, fileName: String, contentType: String): RequestUploadedFile {
        require(fileName.none { it == '\r' || it == '\n' }) { "The file name must not contain line breaks" }
        require(contentType.none { it == '\r' || it == '\n' }) { "The content type must not contain line breaks" }
        val form = MultiPartFormDataContent(
            formData {
                append(
                    "file",
                    bytes,
                    Headers.build {
                        append(HttpHeaders.ContentType, contentType)
                        append(HttpHeaders.ContentDisposition, "filename=${quotedFileName(fileName)}")
                    },
                )
            },
        )
        val uploaded = transport.result(RequestUploadedFile.serializer(), HttpMethod.Post, "api/requests/upload") {
            setBody(form)
        }
        if (uploaded.name.isEmpty()) throw MyItmoException.Empty()
        return uploaded
    }

    override suspend fun downloadRequestTemplateFile(fileId: String): ByteArray =
        transport.bytes(HttpMethod.Get, "api/requests/file/${checkedPath(fileId)}")

    override suspend fun downloadMyRequestFile(data: String): ByteArray =
        transport.bytes(HttpMethod.Get, "api/requests/files/my/${checkedPath(data)}")

    override suspend fun getRequestFormsV2(): List<RequestV2Category> = transport.result(
        ListSerializer(RequestV2Category.serializer()), HttpMethod.Get, "api/requests/v2/forms",
    )

    override suspend fun cancelMyRequest(requestId: Long) {
        transport.send(HttpMethod.Delete, "api/requests/my/$requestId")
    }
}

/** [value] as path segments: rejects empty, `.` and `..` segments, which would point the request elsewhere. */
private fun checkedPath(value: String): String {
    require(value.split('/').none { it.isEmpty() || it == "." || it == ".." }) { "Not a file path" }
    return value
}

/** A file name as browsers quote it in `Content-Disposition` (the HTML form encoding): UTF-8 as is, with `"`
 * percent-encoded.
 */
private fun quotedFileName(fileName: String): String = "\"" + fileName.replace("\"", "%22") + "\""
