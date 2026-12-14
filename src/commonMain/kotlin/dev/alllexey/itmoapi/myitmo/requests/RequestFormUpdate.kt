package dev.alllexey.itmoapi.myitmo.requests

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Current value of one form field for [RequestsApi.updateRequestForm]. */
public data class RequestFormValue(
    /** [RequestField.fieldId]. */
    public val fieldId: Long,
    /** [RequestField.fieldType] as the server sent it. */
    public val fieldType: String,
    /** Encoded value: an option id for a dictionary (comma-joined for multiple choice), `DD.MM.YYYY` for
     * a date, `DD.MM.YYYY HH:mm` for a date-time, plain text otherwise; "" for an empty field.
     */
    public val value: String,
)

/** Visibility changes from `POST /api/requests/form_update`: field ids that became visible or hidden. */
@Serializable
public data class RequestFormUpdate(
    /** [RequestField.fieldId]s that became visible; numbers or numeric strings on the wire. */
    public val show: List<Long> = emptyList(),
    /** [RequestField.fieldId]s that became hidden; numbers or numeric strings on the wire. */
    public val hide: List<Long> = emptyList(),
)

/** Wire body of `form_update`: every field as `{field_id: "<id>", field_type, value}`, without
 * `field_type` for dictionaries, exactly as the site sends it.
 */
@Serializable
internal data class RequestFormUpdateBody(
    @SerialName("changed_field") val changedField: Long,
    @SerialName("current_values") val currentValues: List<RequestFormWireValue>,
)

@Serializable
internal data class RequestFormWireValue(
    @SerialName("field_id") val fieldId: String,
    @SerialName("field_type") val fieldType: String? = null,
    val value: String,
)
