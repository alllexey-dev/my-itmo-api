package dev.alllexey.itmoapi.myitmo.requests

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What `POST /api/requests/send` answered to [RequestsApi.submitRequest]. */
public sealed interface RequestSubmitResult {
    /** The request was filed: `result.reqId`. [requestId] is the id of [RequestsApi.getMyRequest] and
     * [RequestsApi.cancelMyRequest].
     */
    public data class Submitted(public val requestId: Long) : RequestSubmitResult

    /** The server checked the values and filed nothing: `result.error_list`, one entry per rejected field.
     * Seen live as HTTP 400 with `error_code` 112 (for example, an empty required field); the same list on
     * HTTP 200 is read too.
     */
    public data class Invalid(public val errors: List<RequestFieldError>) : RequestSubmitResult
}

/** A validation error of one field from `result.error_list` of `POST /api/requests/send`. */
public data class RequestFieldError(
    /** [RequestField.fieldId] of the rejected field: the wire `id`. */
    public val fieldId: Long,
    /** Localized reason for display, the wire `error_info.text`, for example "Заполните поле"; untrusted wire text. */
    public val errorText: String,
)

/** Wire body of `send`: the visible fields as `{field_id: "<id>", field_type, value}`. */
@Serializable
internal data class RequestSendBody(
    @SerialName("request_id") val requestId: Long,
    val values: List<RequestSendWireValue>,
)

@Serializable
internal data class RequestSendWireValue(
    @SerialName("field_id") val fieldId: String,
    @SerialName("field_type") val fieldType: String,
    val value: String,
)

/** Wire `result` of `send`: `reqId` on success; `error_list` (and `error`, seen null) on validation errors. */
@Serializable
internal data class RequestSendResult(
    @SerialName("reqId") val reqId: Long? = null,
    @SerialName("error_list") val errorList: List<RequestSendWireError> = emptyList(),
    // Seen null next to error_list, type not verified:
    // val error
) {
    val errors: List<RequestFieldError>
        get() = errorList.map { RequestFieldError(it.id ?: it.fieldId ?: 0, it.errorInfo?.text ?: it.errorText.orEmpty()) }
}

/** An entry of `error_list`: `{id, error_info: {text, obj_list}}` as seen live. The older documented shape
 * `{field_id, error_text}` (never seen) is read as a fallback.
 */
@Serializable
internal data class RequestSendWireError(
    val id: Long? = null,
    @SerialName("error_info") val errorInfo: RequestSendWireErrorInfo? = null,
    @SerialName("field_id") val fieldId: Long? = null,
    @SerialName("error_text") val errorText: String? = null,
)

@Serializable
internal data class RequestSendWireErrorInfo(
    val text: String = "",
    // Seen null, type not verified:
    // @SerialName("obj_list") val objList
)
