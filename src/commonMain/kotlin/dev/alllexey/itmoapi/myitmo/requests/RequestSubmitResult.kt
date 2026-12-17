package dev.alllexey.itmoapi.myitmo.requests

import dev.alllexey.itmoapi.core.ItmoApiJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject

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
    /** Localized reason for display, the wire `error_info.text`, for example "Заполните поле"; untrusted wire text.
     * Empty when the server sent none, which the site's code expects for a `multiple_field` with [blockErrors].
     */
    public val errorText: String,
    /** Errors of single blocks and sub-fields of a `multiple_field`, the wire `error_info.obj_list`; empty when
     * it is null (as seen live for other kinds) or absent. Known only from the site's code, which shows them
     * instead of [errorText] when the list is present.
     */
    public val blockErrors: List<RequestBlockError>,
) {
    /** An error without [blockErrors], the shape of every validation error seen live. */
    public constructor(fieldId: Long, errorText: String) : this(fieldId, errorText, emptyList())
}

/** An error of one block, or of one sub-field in a block, of a `multiple_field`: an entry of
 * `error_info.obj_list`. Known only from the site's code; never seen live.
 */
@Serializable
public data class RequestBlockError(
    /** 1-based block number, the wire `part_number`; null when absent or null. */
    @SerialName("part_number")
    public val partNumber: Int? = null,
    /** 1-based sub-field number in [RequestField.multipleFieldData], the wire `field_number`; null for an error
     * of the whole block, which the site shows above it.
     */
    @SerialName("field_number")
    public val fieldNumber: Int? = null,
    /** Localized reason for display, the wire `error_text`; untrusted wire text. Empty when absent or null. */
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

/** Wire `result` of `send`: `reqId` on success; `error_list` (and `error`, seen null) on validation errors. */
@Serializable
internal data class RequestSendResult(
    @SerialName("reqId") val reqId: Long? = null,
    @SerialName("error_list") val errorList: List<RequestSendWireError> = emptyList(),
    // Seen null next to error_list, type not verified:
    // val error
) {
    val errors: List<RequestFieldError>
        get() = errorList.map {
            RequestFieldError(it.id ?: it.fieldId ?: 0, it.errorInfo?.text ?: it.errorText.orEmpty(), it.errorInfo?.objList.orEmpty())
        }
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
    // Seen null live; a list of {part_number, field_number, error_text} in the site's code.
    // Read tolerantly so that an unexpected shape never hides the field errors themselves.
    @SerialName("obj_list")
    @Serializable(with = BlockErrorListSerializer::class)
    val objList: List<RequestBlockError> = emptyList(),
)

/** Reads `obj_list`: entries of an array that decode as [RequestBlockError]; anything else is an empty list. */
internal object BlockErrorListSerializer : KSerializer<List<RequestBlockError>> {
    private val list = ListSerializer(RequestBlockError.serializer())
    override val descriptor: SerialDescriptor = list.descriptor

    override fun deserialize(decoder: Decoder): List<RequestBlockError> {
        val element = (decoder as? JsonDecoder)?.decodeJsonElement() ?: return list.deserialize(decoder)
        val array = element as? JsonArray ?: return emptyList()
        return array.mapNotNull { entry ->
            if (entry !is JsonObject) return@mapNotNull null
            try {
                ItmoApiJson.decodeFromJsonElement(RequestBlockError.serializer(), entry)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }

    override fun serialize(encoder: Encoder, value: List<RequestBlockError>): Unit = list.serialize(encoder, value)
}
