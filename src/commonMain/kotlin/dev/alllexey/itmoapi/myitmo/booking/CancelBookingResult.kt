package dev.alllexey.itmoapi.myitmo.booking

import kotlinx.serialization.json.JsonObject

/**
 * What the server answered to a cancellation ([BookingApi.cancelBooking]), checked live on 2026-12-14.
 *
 * Only the "already cancelled" refusal is read: HTTP 400 with the string `error_code`
 * `already_cancelled_booking` (its `error_details` holds the booking object, which the library does not read).
 * Every other failure stays a [dev.alllexey.itmoapi.core.MyItmoException] thrown by the call.
 */
public sealed interface CancelBookingResult {

    /** Cancelled now: HTTP 200 with a null `result`. The booking has status 7 and stays in [BookingApi.getMyBookings]. */
    public data object Cancelled : CancelBookingResult

    /** The booking was cancelled before (status 7); nothing changed. Safe to treat as done. */
    public data object AlreadyCancelled : CancelBookingResult
}

/** The envelope code of a repeated cancellation. */
private const val ALREADY_CANCELLED_CODE = "already_cancelled_booking"

/** The repeated cancellation on HTTP 400, told apart by its string `error_code`; null for any other answer. */
internal fun cancelRefusalOf(status: Int, body: JsonObject): CancelBookingResult? =
    if (status == 400 && body.stringOrNull("error_code") == ALREADY_CANCELLED_CODE) CancelBookingResult.AlreadyCancelled else null
