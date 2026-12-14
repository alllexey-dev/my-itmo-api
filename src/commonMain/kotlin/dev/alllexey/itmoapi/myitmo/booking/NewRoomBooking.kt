package dev.alllexey.itmoapi.myitmo.booking

import dev.alllexey.itmoapi.core.ItmoApiJson
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.format.char
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A room booking to create with [BookingApi.createBooking] or to send as the new state of a booking with
 * [BookingApi.updateBooking].
 *
 * The library sends what it is given and checks nothing, and neither does the server: a live check (2026-12-14)
 * created bookings that ended before they started, had more participants than the room holds, lay outside
 * 08:00-23:00, had the phone `123` or overlapped another booking of the same owner in the same room. The only
 * rule the server enforces is the start date (see [CreateBookingResult]). The app must check the rest before calling, as the site does:
 * - [end] after [start], between 08:00 and 23:00 Moscow time, at least 30 minutes long, not in the past;
 * - the date within the horizon: today .. today + [BookingRoomCategory.maxDays] - 1 (the server refuses
 *   today + maxDays);
 * - no overlap with bookings in statuses 1, 2, 5, 6, 8 ([BookingApi.getRoomBookings]);
 * - [participants] within [BookingRoom.minCapacity]..[BookingRoom.maxCapacity];
 * - [contactPhone] exactly `+7 (XXX) XXX-XX-XX`, see [formatPhone];
 * - not the user among [coBookers] (the site refuses it; the server accepted it).
 *
 * The phone and the co-bookers are personal data: [toString] leaves them out.
 */
public data class NewRoomBooking(
    /** Room to book, [BookingRoom.roomId]. */
    public val roomId: Long,
    /** Event name. */
    public val name: String,
    /** Number of participants. */
    public val participants: Int,
    /** Contact phone, `+7 (XXX) XXX-XX-XX` as the site sends it; [formatPhone] makes it from the stored one. */
    public val contactPhone: String,
    /** Start in Moscow time; sent as `YYYY-MM-DD HH:mm`, seconds are dropped. */
    public val start: LocalDateTime,
    /** End in Moscow time; sent as `YYYY-MM-DD HH:mm`, seconds are dropped. */
    public val end: LocalDateTime,
    /** Comment, may be empty. [RoomBooking.additionalInfo] reads an empty one back as null. */
    public val additionalInfo: String = "",
    /** ISU numbers of co-bookers, sent as `co_bookers` the way the site sends them; the server accepts them and
     * [RoomBooking.coBookers] reads them back with names (checked live on 2026-12-14). The server does not refuse
     * the owner as a co-booker; the site does. Whether other co-bookers are notified is unknown. Find people with
     * [dev.alllexey.itmoapi.myitmo.personalities.PersonalitiesApi.searchPersonalities], as the site does.
     */
    public val coBookers: List<Long> = emptyList(),
    /** Equipment to book, sent as `equipment`: [BookingEquipment.count] is how many items to book. Pick it from
     * [BookingRoom.equipment]; empty when the room has none. Known from the site's code only.
     */
    public val equipment: List<BookingEquipment> = emptyList(),
    /** Whether technical support is needed, sent as `tech_support`. Known from the site's code only. */
    public val techSupport: Boolean = false,
) {
    override fun toString(): String =
        "NewRoomBooking(roomId=$roomId, start=$start, end=$end, participants=$participants, details=[redacted])"

    public companion object {
        /** The phone in the `+7 (XXX) XXX-XX-XX` form the site sends in a booking, or null when [phone] is not a
         * Russian mobile number. [BookingUserStatus.phoneNumber] comes as `+7XXXXXXXXXX`; this also accepts
         * the formatted form, an `8` instead of `+7` and ten digits without the country code.
         */
        public fun formatPhone(phone: String): String? {
            if (phone.any { !it.isDigit() && it !in PHONE_PUNCTUATION }) return null
            val digits = phone.filter { it.isDigit() }
            val international = phone.trimStart().startsWith("+")
            val national = when {
                international -> digits.takeIf { it.length == 11 && it[0] == '7' }?.substring(1) ?: return null
                digits.length == 10 -> digits
                digits.length == 11 && (digits[0] == '7' || digits[0] == '8') -> digits.substring(1)
                else -> return null
            }
            return "+7 (${national.substring(0, 3)}) ${national.substring(3, 6)}-${national.substring(6, 8)}-${national.substring(8)}"
        }

        private const val PHONE_PUNCTUATION = "+()- "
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
        put("co_bookers", coBookersJson())
        put("start_datetime", JsonPrimitive(BOOKING_DATE_TIME.format(start.toMinute())))
        put("end_datetime", JsonPrimitive(BOOKING_DATE_TIME.format(end.toMinute())))
        put("room_id", roomId)
        put("equipment", equipmentJson())
        put("tech_support", techSupport)
    })
}

/** The PATCH body, as the site's code sends it: an array with one booking that carries its id and the event name
 * twice, as `event_name` and `name`.
 */
internal fun NewRoomBooking.toWireUpdateBody(bookingId: Long): JsonArray = buildJsonArray {
    add(buildJsonObject {
        put("booking_id", bookingId)
        put("room_id", roomId)
        put("start_datetime", JsonPrimitive(BOOKING_DATE_TIME.format(start.toMinute())))
        put("end_datetime", JsonPrimitive(BOOKING_DATE_TIME.format(end.toMinute())))
        put("event_name", name)
        put("name", name)
        put("participants", participants)
        put("contact_phone", contactPhone)
        put("additional_info", additionalInfo)
        put("co_bookers", coBookersJson())
        put("equipment", equipmentJson())
        put("tech_support", techSupport)
    })
}

private fun NewRoomBooking.coBookersJson(): JsonArray = JsonArray(coBookers.map { JsonPrimitive(it) })

private fun NewRoomBooking.equipmentJson() =
    ItmoApiJson.encodeToJsonElement(ListSerializer(BookingEquipment.serializer()), equipment)
