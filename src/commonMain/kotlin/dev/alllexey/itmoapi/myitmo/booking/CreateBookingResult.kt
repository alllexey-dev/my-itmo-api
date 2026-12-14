package dev.alllexey.itmoapi.myitmo.booking

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What the server decided about a new booking ([BookingApi.createBooking]).
 *
 * The start date is the only rule the server was seen to enforce (checked live on 2026-12-14). It refuses with
 * HTTP 500 and the envelope `{"error_code": "internal_server_error", "error_details": "..."}`, which the library
 * reads as [TooLate] or [TooEarly]. Every other failure, an HTTP 500 with other details included, stays a
 * [dev.alllexey.itmoapi.core.MyItmoException] thrown by the call.
 */
public sealed interface CreateBookingResult {

    /** Booked: the server answered with the new booking's id and status (2, sent, in every observed answer). */
    public data class Created(
        /** Identifier of the new booking; pass it to [BookingApi.cancelBooking]. */
        public val bookingId: Long,
        /** Status of the new booking, see [BookingStatus]. */
        public val statusId: Int,
    ) : CreateBookingResult

    /** Refused: the start has passed (`start_datetime is too late`). Nothing was created. */
    public data object TooLate : CreateBookingResult

    /** Refused: the start date is beyond the booking horizon (`start_datetime is too early`). For a category with
     * [BookingRoomCategory.maxDays] 7 the server accepted today + 6 days and refused today + 7, at any time of day.
     * Nothing was created.
     */
    public data object TooEarly : CreateBookingResult
}

/** One entry of the POST answer's `result` list, `{"status": 2, "booking_id": 123}`. */
@Serializable
internal class CreatedBookingWire(
    @SerialName("booking_id") val bookingId: Long,
    @SerialName("status") val statusId: Int,
)

/** The envelope code of the horizon refusal; the same code comes with any server failure. */
private const val SERVER_ERROR_CODE = "internal_server_error"

/** The horizon refusal on HTTP 500, told apart only by `error_details`; null for any other answer. */
internal fun horizonRefusalOf(status: Int, body: JsonObject): CreateBookingResult? {
    if (status != 500) return null
    if (body.stringOrNull("error_code") != SERVER_ERROR_CODE) return null
    return when (body.stringOrNull("error_details")) {
        "start_datetime is too late" -> CreateBookingResult.TooLate
        "start_datetime is too early" -> CreateBookingResult.TooEarly
        else -> null
    }
}

internal fun JsonObject.stringOrNull(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
