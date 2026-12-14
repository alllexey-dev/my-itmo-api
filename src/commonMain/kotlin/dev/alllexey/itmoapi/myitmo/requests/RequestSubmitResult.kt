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
     * Read whatever the HTTP status and `error_code` of that answer: neither has been recorded.
     */
    public data class Invalid(public val errors: List<RequestFieldError>) : RequestSubmitResult
}

/** A validation error of one field from `result.error_list` of `POST /api/requests/send`. */
@Serializable
public data class RequestFieldError(
    /** [RequestField.fieldId] of the rejected field; a number or a numeric string on the wire. */
    @SerialName("field_id")
    public val fieldId: Long = 0,
    /** Localized reason for display; untrusted wire text. */
    @SerialName("error_text")
    public val errorText: String = "",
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

/** Wire `result` of `send`: `reqId` on success, `error_list` on validation errors. */
@Serializable
internal data class RequestSendResult(
    @SerialName("reqId") val reqId: Long? = null,
    @SerialName("error_list") val errorList: List<RequestFieldError> = emptyList(),
)
