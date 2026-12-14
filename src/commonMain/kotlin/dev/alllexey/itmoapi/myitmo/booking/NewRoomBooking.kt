package dev.alllexey.itmoapi.myitmo.booking

import dev.alllexey.itmoapi.core.MOSCOW
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.format.char
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A room booking to create with [BookingApi.createBooking].
 *
 * The library sends what it is given and checks nothing. The rules the site enforces on its own side, which the
 * app should check before calling (the server's own checks are unknown):
 * - between 08:00 and 23:00 Moscow time, at least 30 minutes long, not in the past;
 * - the date within the category's horizon, [BookingRoomCategory.minDays]..[BookingRoomCategory.maxDays] days
 *   from today;
 * - no overlap with bookings in statuses 1, 2, 5, 6, 8 ([BookingApi.getRoomBookings]);
 * - [participants] within [BookingRoom.minCapacity]..[BookingRoom.maxCapacity];
 * - [contactPhone] exactly `+7 (XXX) XXX-XX-XX`.
 *
 * Co-bookers, equipment and technical support are not supported: the booking is sent with none.
 * The phone is personal data: [toString] leaves it out.
 */
public data class NewRoomBooking(
    /** Room to book, [BookingRoom.roomId]. */
    public val roomId: Long,
    /** Event name. */
    public val name: String,
    /** Number of participants. */
    public val participants: Int,
    /** Contact phone, `+7 (XXX) XXX-XX-XX`. */
    public val contactPhone: String,
    /** Start in Moscow time; sent as `YYYY-MM-DD HH:mm`, seconds are dropped. */
    public val start: LocalDateTime,
    /** End in Moscow time; sent as `YYYY-MM-DD HH:mm`, seconds are dropped. */
    public val end: LocalDateTime,
    /** Comment, may be empty. */
    public val additionalInfo: String = "",
) {
    override fun toString(): String =
        "NewRoomBooking(roomId=$roomId, start=$start, end=$end, participants=$participants, details=[redacted])"
}

/** What [BookingApi.createBooking] sent and the server accepted.
 *
 * The POST answers without the id of the new booking. To get it, call [BookingApi.getMyBookings] and pass the
 * result to [findIn]; the new booking starts in status 2 (sent).
 */
public data class CreatedRoomBooking(
    /** Booked room, [BookingRoom.roomId]. */
    public val roomId: Long,
    /** Start in Moscow time, to the minute, as sent. */
    public val start: LocalDateTime,
    /** End in Moscow time, to the minute, as sent. */
    public val end: LocalDateTime,
) {
    /** The booking of the same room, start and end among [bookings] (from [BookingApi.getMyBookings]); the one
     * with the greatest id when there are several (an earlier cancelled one, for example), null when none matches.
     */
    public fun findIn(bookings: List<RoomBooking>): RoomBooking? {
        val from = start.toInstant(MOSCOW)
        val to = end.toInstant(MOSCOW)
        return bookings.filter { it.room.roomId == roomId && it.start == from && it.end == to }.maxByOrNull { it.bookingId }
    }
}

private val BOOKING_DATE_TIME = LocalDateTime.Format {
    date(LocalDate.Formats.ISO)
    char(' ')
    hour()
    char(':')
    minute()
}

/** Drops seconds and smaller units: the wire format has minutes only. */
internal fun LocalDateTime.toMinute(): LocalDateTime = LocalDateTime(date, LocalTime(hour, minute))

/** The POST body: an array with exactly one booking, in the shape the site sends. */
internal fun NewRoomBooking.toWireBody(): JsonArray = buildJsonArray {
    add(buildJsonObject {
        put("name", name)
        put("additional_info", additionalInfo)
        put("participants", participants)
        put("contact_phone", contactPhone)
        put("event_id", JsonNull)
        put("co_bookers", JsonArray(emptyList()))
        put("start_datetime", JsonPrimitive(BOOKING_DATE_TIME.format(start)))
        put("end_datetime", JsonPrimitive(BOOKING_DATE_TIME.format(end)))
        put("room_id", roomId)
        put("equipment", JsonArray(emptyList()))
        put("tech_support", false)
    })
}
